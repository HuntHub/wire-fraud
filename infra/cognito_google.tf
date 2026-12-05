variable "google_oauth_client_id" {
  description = "Google OAuth 2.0 Web client ID. Empty disables Google SSO."
  type        = string
  default     = ""
}

variable "google_oauth_client_secret" {
  description = "Google OAuth 2.0 Web client secret. Empty disables Google SSO."
  type        = string
  sensitive   = true
  default     = ""
}

variable "google_sso_default_role" {
  description = "Desk role group for Google federated users (no self-serve picker)."
  type        = string
  default     = "CONTROLLER"
}

variable "google_sso_tenants" {
  description = "Tenant ids granted to Google federated users via pre-token group override."
  type        = list(string)
  default     = ["northstar", "harbor"]
}

locals {
  google_sso_enabled = trimspace(var.google_oauth_client_id) != "" && trimspace(var.google_oauth_client_secret) != ""
}

data "archive_file" "cognito_pre_token" {
  type        = "zip"
  source_file = "${path.module}/lambdas/cognito_pre_token/index.js"
  output_path = "${path.module}/.terraform/cognito_pre_token.zip"
}

resource "aws_iam_role" "cognito_pre_token" {
  name               = "wire-approval-cognito-pre-token"
  assume_role_policy = data.aws_iam_policy_document.lambda_assume.json
}

resource "aws_iam_role_policy_attachment" "cognito_pre_token_logs" {
  role       = aws_iam_role.cognito_pre_token.name
  policy_arn = "arn:${data.aws_partition.current.partition}:iam::aws:policy/service-role/AWSLambdaBasicExecutionRole"
}

resource "aws_lambda_function" "cognito_pre_token" {
  function_name = "wire-approval-cognito-pre-token"
  role          = aws_iam_role.cognito_pre_token.arn
  handler       = "index.handler"
  runtime       = "nodejs20.x"
  filename      = data.archive_file.cognito_pre_token.output_path
  source_code_hash = data.archive_file.cognito_pre_token.output_base64sha256
  timeout       = 5

  environment {
    variables = {
      GOOGLE_SSO_ROLE    = var.google_sso_default_role
      GOOGLE_SSO_TENANTS = join(",", var.google_sso_tenants)
    }
  }
}

resource "aws_lambda_permission" "cognito_pre_token" {
  statement_id  = "AllowCognitoPreToken"
  action        = "lambda:InvokeFunction"
  function_name = aws_lambda_function.cognito_pre_token.function_name
  principal     = "cognito-idp.amazonaws.com"
  source_arn    = aws_cognito_user_pool.desk.arn
}

resource "aws_cognito_identity_provider" "google" {
  count = local.google_sso_enabled ? 1 : 0

  user_pool_id  = aws_cognito_user_pool.desk.id
  provider_name = "Google"
  provider_type = "Google"

  provider_details = {
    client_id                     = var.google_oauth_client_id
    client_secret                 = var.google_oauth_client_secret
    authorize_scopes              = "openid email profile"
    attributes_url_add_attributes = "true"
  }

  attribute_mapping = {
    email    = "email"
    username = "sub"
  }
}
