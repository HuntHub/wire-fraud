locals {
  worker_pkg = "com.wireapproval.features.transfers.${var.version_tag}.worker"

  workers = {
    score = {
      function_name = "wire-approval-validate-and-score${var.name_suffix}"
      handler       = "${local.worker_pkg}.ValidateAndScoreRiskHandler::handleRequest"
      timeout       = 30
    }
    gate = {
      function_name = "wire-approval-create-gate${var.name_suffix}"
      handler       = "${local.worker_pkg}.CreateGateTokenHandler::handleRequest"
      timeout       = 30
    }
    finalize = {
      function_name = "wire-approval-finalize${var.name_suffix}"
      handler       = "${local.worker_pkg}.FinalizeReleaseHandler::handleRequest"
      timeout       = 30
    }
    rejection = {
      function_name = "wire-approval-rejection${var.name_suffix}"
      handler       = "${local.worker_pkg}.HandleRejectionOrTimeoutHandler::handleRequest"
      timeout       = 30
    }
    quarantine = {
      function_name = "wire-approval-quarantine${var.name_suffix}"
      handler       = "${local.worker_pkg}.QuarantineHandler::handleRequest"
      timeout       = 30
    }
  }

  routes = {
    list   = "GET /api/${var.version_tag}/transfers"
    get    = "GET /api/${var.version_tag}/transfers/{proxy+}"
    create = "POST /api/${var.version_tag}/transfers"
    decide = "POST /api/${var.version_tag}/transfers/{proxy+}"
  }
}

resource "aws_iam_role" "worker" {
  for_each           = local.workers
  name_prefix        = "wire-approval-${each.key}${var.name_suffix}-"
  assume_role_policy = var.lambda_assume_json
}

resource "aws_iam_role_policy_attachment" "worker_logs" {
  for_each   = local.workers
  role       = aws_iam_role.worker[each.key].name
  policy_arn = "arn:${var.partition}:iam::aws:policy/service-role/AWSLambdaBasicExecutionRole"
}

resource "aws_iam_role_policy_attachment" "worker_table" {
  for_each   = local.workers
  role       = aws_iam_role.worker[each.key].name
  policy_arn = var.table_policy_arn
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
  s3_bucket         = var.jar_s3_bucket
  s3_key            = var.jar_s3_key
  source_code_hash  = var.jar_hash
  publish           = true

  snap_start {
    apply_on = "PublishedVersions"
  }

  environment {
    variables = {
      TABLE_NAME = var.table_name
    }
  }
}

resource "aws_lambda_alias" "worker" {
  for_each = local.workers

  name             = "live"
  function_name    = aws_lambda_function.worker[each.key].function_name
  function_version = aws_lambda_function.worker[each.key].version
}

resource "aws_cloudwatch_log_group" "state_machine" {
  name              = "/aws/vendedlogs/states/WireApprovalStateMachine${var.name_suffix}"
  retention_in_days = 7
}

data "aws_iam_policy_document" "states_assume" {
  statement {
    actions = ["sts:AssumeRole"]
    principals {
      type        = "Service"
      identifiers = ["states.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "state_machine" {
  name_prefix        = "wire-approval-states${var.name_suffix}-"
  assume_role_policy = data.aws_iam_policy_document.states_assume.json
}

data "aws_iam_policy_document" "state_machine" {
  statement {
    actions = ["lambda:InvokeFunction"]
    resources = [
      aws_lambda_alias.worker["score"].arn,
      aws_lambda_alias.worker["gate"].arn,
      aws_lambda_alias.worker["finalize"].arn,
      aws_lambda_alias.worker["rejection"].arn,
      aws_lambda_alias.worker["quarantine"].arn,
    ]
  }

  statement {
    actions = [
      "logs:CreateLogDelivery",
      "logs:GetLogDelivery",
      "logs:UpdateLogDelivery",
      "logs:DeleteLogDelivery",
      "logs:ListLogDeliveries",
      "logs:PutResourcePolicy",
      "logs:DescribeResourcePolicies",
      "logs:DescribeLogGroups",
    ]
    resources = ["*"]
  }

  statement {
    actions = [
      "logs:CreateLogStream",
      "logs:PutLogEvents",
    ]
    resources = ["${aws_cloudwatch_log_group.state_machine.arn}:*"]
  }
}

resource "aws_iam_role_policy" "state_machine" {
  name   = "invoke-and-log"
  role   = aws_iam_role.state_machine.id
  policy = data.aws_iam_policy_document.state_machine.json
}

resource "aws_sfn_state_machine" "wire" {
  name     = "WireApprovalStateMachine${var.name_suffix}"
  type     = "STANDARD"
  role_arn = aws_iam_role.state_machine.arn

  definition = templatefile("${path.module}/asl.tftpl", {
    partition            = var.partition
    score_alias_arn      = aws_lambda_alias.worker["score"].arn
    gate_alias_arn       = aws_lambda_alias.worker["gate"].arn
    finalize_alias_arn   = aws_lambda_alias.worker["finalize"].arn
    rejection_alias_arn  = aws_lambda_alias.worker["rejection"].arn
    quarantine_alias_arn = aws_lambda_alias.worker["quarantine"].arn
  })

  logging_configuration {
    log_destination        = "${aws_cloudwatch_log_group.state_machine.arn}:*"
    include_execution_data = true
    level                  = "ERROR"
  }

  depends_on = [aws_iam_role_policy.state_machine]
}

resource "aws_apigatewayv2_route" "transfers" {
  for_each           = local.routes
  api_id             = var.api_id
  route_key          = each.value
  target             = "integrations/${var.api_integration_id}"
  authorization_type = var.authorization_type
  authorizer_id      = var.authorization_type == "JWT" ? var.authorizer_id : null
}
