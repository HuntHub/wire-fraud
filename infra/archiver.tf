data "aws_iam_policy_document" "lambda_assume" {
  statement {
    actions = ["sts:AssumeRole"]
    principals {
      type        = "Service"
      identifiers = ["lambda.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "archiver" {
  name_prefix        = "wire-approval-archiver-"
  assume_role_policy = data.aws_iam_policy_document.lambda_assume.json
}

resource "aws_iam_role_policy_attachment" "archiver_logs" {
  role       = aws_iam_role.archiver.name
  policy_arn = "arn:${data.aws_partition.current.partition}:iam::aws:policy/service-role/AWSLambdaBasicExecutionRole"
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
  role   = aws_iam_role.archiver.id
  policy = data.aws_iam_policy_document.archiver.json
}

resource "aws_lambda_function" "archiver" {
  function_name    = "wire-approval-audit-archiver"
  role             = aws_iam_role.archiver.arn
  runtime          = "java21"
  architectures    = ["arm64"]
  memory_size      = 1024
  timeout          = 30
  handler          = "com.wireapproval.platform.archiver.AuditStreamArchiverHandler::handleRequest"
  s3_bucket         = local.jar_s3_bucket
  s3_key            = local.jar_s3_key
  source_code_hash  = local.jar_hash
  publish           = true

  snap_start {
    apply_on = "PublishedVersions"
  }

  environment {
    variables = {
      AUDIT_BUCKET_NAME = aws_s3_bucket.audit.bucket
    }
  }
}

resource "aws_lambda_alias" "archiver" {
  name             = "live"
  function_name    = aws_lambda_function.archiver.function_name
  function_version = aws_lambda_function.archiver.version
}

resource "aws_lambda_event_source_mapping" "audit_stream" {
  event_source_arn       = aws_dynamodb_table.wire.stream_arn
  function_name          = aws_lambda_alias.archiver.arn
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
  function_name = aws_lambda_function.archiver.function_name
  qualifier     = aws_lambda_alias.archiver.name
  principal     = "dynamodb.amazonaws.com"
  source_arn    = aws_dynamodb_table.wire.stream_arn
}
