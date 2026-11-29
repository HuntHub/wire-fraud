locals {
  jar_file = abspath("${path.module}/${var.jar_path}")
  jar_hash = filebase64sha256(local.jar_file)

  workers = {
    score = {
      function_name = "wire-approval-validate-and-score"
      handler       = "com.wireapproval.worker.ValidateAndScoreRiskHandler::handleRequest"
      timeout       = 30
      reads_table   = true
      reads_bucket  = false
    }
    gate = {
      function_name = "wire-approval-create-gate"
      handler       = "com.wireapproval.worker.CreateGateTokenHandler::handleRequest"
      timeout       = 30
      reads_table   = true
      reads_bucket  = false
    }
    finalize = {
      function_name = "wire-approval-finalize"
      handler       = "com.wireapproval.worker.FinalizeReleaseHandler::handleRequest"
      timeout       = 30
      reads_table   = true
      reads_bucket  = false
    }
    rejection = {
      function_name = "wire-approval-rejection"
      handler       = "com.wireapproval.worker.HandleRejectionOrTimeoutHandler::handleRequest"
      timeout       = 30
      reads_table   = true
      reads_bucket  = false
    }
    quarantine = {
      function_name = "wire-approval-quarantine"
      handler       = "com.wireapproval.worker.QuarantineHandler::handleRequest"
      timeout       = 30
      reads_table   = true
      reads_bucket  = false
    }
    archiver = {
      function_name = "wire-approval-audit-archiver"
      handler       = "com.wireapproval.worker.AuditStreamArchiverHandler::handleRequest"
      timeout       = 30
      reads_table   = false
      reads_bucket  = true
    }
  }
}

data "aws_iam_policy_document" "lambda_assume" {
  statement {
    actions = ["sts:AssumeRole"]
    principals {
      type        = "Service"
      identifiers = ["lambda.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "worker" {
  for_each           = local.workers
  name_prefix        = "wire-approval-${each.key}-"
  assume_role_policy = data.aws_iam_policy_document.lambda_assume.json
}

resource "aws_iam_role_policy_attachment" "worker_logs" {
  for_each   = local.workers
  role       = aws_iam_role.worker[each.key].name
  policy_arn = "arn:${data.aws_partition.current.partition}:iam::aws:policy/service-role/AWSLambdaBasicExecutionRole"
}

data "aws_iam_policy_document" "table_access" {
  statement {
    sid = "ReadWriteTable"
    actions = [
      "dynamodb:BatchGetItem",
      "dynamodb:BatchWriteItem",
      "dynamodb:ConditionCheckItem",
      "dynamodb:DeleteItem",
      "dynamodb:DescribeTable",
      "dynamodb:GetItem",
      "dynamodb:PutItem",
      "dynamodb:Query",
      "dynamodb:Scan",
      "dynamodb:UpdateItem",
    ]
    resources = [
      aws_dynamodb_table.wire.arn,
      "${aws_dynamodb_table.wire.arn}/index/*",
    ]
  }

  statement {
    sid       = "DenyDelete"
    effect    = "Deny"
    actions   = ["dynamodb:DeleteItem"]
    resources = [aws_dynamodb_table.wire.arn]
  }

  statement {
    sid       = "DenyEventAttributeUpdates"
    effect    = "Deny"
    actions   = ["dynamodb:UpdateItem"]
    resources = [aws_dynamodb_table.wire.arn]
    condition {
      test     = "ForAnyValue:StringEquals"
      variable = "dynamodb:Attributes"
      values   = ["currentHash", "prevEventHash", "eventType", "eventId"]
    }
  }
}

resource "aws_iam_policy" "table_access" {
  name_prefix = "wire-approval-table-"
  policy      = data.aws_iam_policy_document.table_access.json
}

resource "aws_iam_role_policy_attachment" "worker_table" {
  for_each   = { for key, worker in local.workers : key => worker if worker.reads_table }
  role       = aws_iam_role.worker[each.key].name
  policy_arn = aws_iam_policy.table_access.arn
}

data "aws_iam_policy_document" "archiver" {
  statement {
    actions = [
      "dynamodb:DescribeStream",
      "dynamodb:GetRecords",
      "dynamodb:GetShardIterator",
      "dynamodb:ListStreams",
    ]
    resources = [aws_dynamodb_table.wire.stream_arn]
  }

  statement {
    actions = [
      "s3:PutObject",
      "s3:PutObjectRetention",
      "s3:AbortMultipartUpload",
    ]
    resources = ["${aws_s3_bucket.audit.arn}/audit/*"]
  }
}

resource "aws_iam_role_policy" "archiver" {
  name   = "audit-archive"
  role   = aws_iam_role.worker["archiver"].id
  policy = data.aws_iam_policy_document.archiver.json
}

resource "aws_lambda_function" "worker" {
  for_each = local.workers

  function_name    = each.value.function_name
  role             = aws_iam_role.worker[each.key].arn
  runtime          = "java21"
  architectures    = ["arm64"]
  memory_size      = 1024
  timeout          = each.value.timeout
  handler          = each.value.handler
  filename         = local.jar_file
  source_code_hash = local.jar_hash
  publish          = true

  snap_start {
    apply_on = "PublishedVersions"
  }

  environment {
    variables = merge(
      each.value.reads_table ? { TABLE_NAME = aws_dynamodb_table.wire.name } : {},
      each.value.reads_bucket ? { AUDIT_BUCKET_NAME = aws_s3_bucket.audit.bucket } : {},
    )
  }
}

resource "aws_lambda_alias" "worker" {
  for_each = local.workers

  name             = "live"
  function_name    = aws_lambda_function.worker[each.key].function_name
  function_version = aws_lambda_function.worker[each.key].version
}

resource "aws_lambda_event_source_mapping" "audit_stream" {
  event_source_arn       = aws_dynamodb_table.wire.stream_arn
  function_name          = aws_lambda_alias.worker["archiver"].arn
  starting_position      = "LATEST"
  batch_size             = 25
  maximum_retry_attempts = 0

  filter_criteria {
    filter {
      pattern = jsonencode({
        eventName = ["INSERT"]
        dynamodb = {
          NewImage = {
            SK = { S = [{ prefix = "EVENT#" }] }
          }
        }
      })
    }
    filter {
      pattern = jsonencode({
        eventName = ["INSERT"]
        dynamodb = {
          NewImage = {
            SK = { S = ["METADATA"] }
          }
        }
      })
    }
    filter {
      pattern = jsonencode({
        eventName = ["MODIFY"]
        dynamodb = {
          NewImage = {
            SK = { S = ["METADATA"] }
          }
        }
      })
    }
  }

  depends_on = [aws_iam_role_policy.archiver]
}

resource "aws_lambda_permission" "audit_stream" {
  statement_id  = "AllowDynamoDBStream"
  action        = "lambda:InvokeFunction"
  function_name = aws_lambda_function.worker["archiver"].function_name
  qualifier     = aws_lambda_alias.worker["archiver"].name
  principal     = "dynamodb.amazonaws.com"
  source_arn    = aws_dynamodb_table.wire.stream_arn
}
