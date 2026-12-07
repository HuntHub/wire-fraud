locals {
  state_machine_arn_prefix = "arn:${data.aws_partition.current.partition}:states:${data.aws_region.current.name}:${data.aws_caller_identity.current.account_id}:stateMachine:WireApprovalStateMachine"
}

resource "aws_iam_role" "api" {
  name_prefix        = "wire-approval-api-"
  assume_role_policy = data.aws_iam_policy_document.lambda_assume.json
}

resource "aws_iam_role_policy_attachment" "api_logs" {
  role       = aws_iam_role.api.name
  policy_arn = "arn:${data.aws_partition.current.partition}:iam::aws:policy/service-role/AWSLambdaBasicExecutionRole"
}

resource "aws_iam_role_policy_attachment" "api_table" {
  role       = aws_iam_role.api.name
  policy_arn = aws_iam_policy.table_access.arn
}

data "aws_iam_policy_document" "api_states" {
  statement {
    actions = [
      "states:StartExecution",
      "states:SendTaskSuccess",
      "states:SendTaskFailure",
    ]
    resources = [
      "${local.state_machine_arn_prefix}*",
    ]
  }
}

resource "aws_iam_role_policy" "api_states" {
  name   = "start-and-callback"
  role   = aws_iam_role.api.id
  policy = data.aws_iam_policy_document.api_states.json
}

data "aws_iam_policy_document" "api_cognito_groups" {
  statement {
    actions = [
      "cognito-idp:AdminAddUserToGroup",
      "cognito-idp:AdminGetUser",
    ]
    resources = [aws_cognito_user_pool.desk.arn]
  }
}

resource "aws_iam_role_policy" "api_cognito_groups" {
  name   = "invite-cognito-groups"
  role   = aws_iam_role.api.id
  policy = data.aws_iam_policy_document.api_cognito_groups.json
}

resource "random_password" "invite_hmac" {
  length  = 48
  special = false
}

resource "aws_lambda_function" "api" {
  function_name    = "wire-approval-api"
  role             = aws_iam_role.api.arn
  runtime          = "java21"
  architectures    = ["arm64"]
  memory_size      = 1024
  timeout          = 29
  handler          = "com.wireapproval.platform.runtime.StreamLambdaHandler::handleRequest"
  s3_bucket         = local.jar_s3_bucket
  s3_key            = local.jar_s3_key
  source_code_hash  = local.jar_hash
  publish           = true

  snap_start {
    apply_on = "PublishedVersions"
  }

  environment {
    variables = {
      TABLE_NAME               = aws_dynamodb_table.wire.name
      STATE_MACHINE_ARN_PREFIX = local.state_machine_arn_prefix
      COGNITO_USER_POOL_ID     = aws_cognito_user_pool.desk.id
      INVITE_HMAC_SECRET       = random_password.invite_hmac.result
    }
  }
}

resource "aws_lambda_alias" "api" {
  name             = "live"
  function_name    = aws_lambda_function.api.function_name
  function_version = aws_lambda_function.api.version
}

resource "aws_apigatewayv2_api" "http" {
  name          = "wire-approval-api"
  protocol_type = "HTTP"

  cors_configuration {
    allow_headers = [
      "content-type",
      "authorization",
      "x-user-id",
      "x-user-role",
      "x-tenant-id",
      "idempotency-key",
    ]
    allow_methods = ["GET", "POST", "PUT", "DELETE", "OPTIONS"]
    allow_origins = [
      "https://${aws_cloudfront_distribution.desk.domain_name}",
      "http://127.0.0.1:5173",
      "http://localhost:5173",
      "http://127.0.0.1:5174",
      "http://localhost:5174",
    ]
  }
}

resource "aws_apigatewayv2_integration" "api" {
  api_id                 = aws_apigatewayv2_api.http.id
  integration_type       = "AWS_PROXY"
  integration_uri        = aws_lambda_alias.api.invoke_arn
  payload_format_version = "1.0"
}

resource "aws_apigatewayv2_route" "invites_redeem" {
  api_id             = aws_apigatewayv2_api.http.id
  route_key          = "POST /api/v2/invites/redeem"
  target             = "integrations/${aws_apigatewayv2_integration.api.id}"
  authorization_type = local.api_jwt_authorization.authorization_type
  authorizer_id      = local.api_jwt_authorization.authorizer_id
}

resource "aws_apigatewayv2_stage" "default" {
  api_id      = aws_apigatewayv2_api.http.id
  name        = "$default"
  auto_deploy = true
}

resource "aws_lambda_permission" "http_api" {
  statement_id  = "AllowHttpApi"
  action        = "lambda:InvokeFunction"
  function_name = aws_lambda_function.api.function_name
  qualifier     = aws_lambda_alias.api.name
  principal     = "apigateway.amazonaws.com"
  source_arn    = "${aws_apigatewayv2_api.http.execution_arn}/*/*"
}
