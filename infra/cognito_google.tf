variable "google_oauth_client_id" {
  description = "Optional override for Google OAuth client ID. Prefer SSM /wire-approval/google-oauth-client-id (see ./scripts/seed-google-sso-ssm)."
  type        = string
  default     = ""
}

variable "google_oauth_client_secret" {
  description = "Optional override for Google OAuth client secret. Prefer SSM /wire-approval/google-oauth-client-secret."
  type        = string
  sensitive   = true
  default     = ""
}

variable "google_sso_managed" {
  description = "When true (default), Google IdP stays enabled and credentials come from SSM unless TF_VAR overrides are set. Set false only for an intentional SSO teardown."
  type        = bool
  default     = true
}

variable "google_sso_default_role" {
  description = "Unused (signed invites assign role_*). Kept for TF var compatibility."
  type        = string
  default     = "CONTROLLER"
}

variable "google_sso_tenants" {
  description = "Unused (signed invites assign tenant_*). Kept for TF var compatibility."
  type        = list(string)
  default     = ["northstar", "harbor"]
}

data "aws_ssm_parameter" "google_oauth_client_id" {
  count = var.google_sso_managed && trimspace(var.google_oauth_client_id) == "" ? 1 : 0
  name  = "/wire-approval/google-oauth-client-id"
}

data "aws_ssm_parameter" "google_oauth_client_secret" {
  count           = var.google_sso_managed && trimspace(var.google_oauth_client_secret) == "" ? 1 : 0
  name            = "/wire-approval/google-oauth-client-secret"
  with_decryption = true
}

locals {
  google_oauth_client_id = trimspace(var.google_oauth_client_id) != "" ? var.google_oauth_client_id : (
    length(data.aws_ssm_parameter.google_oauth_client_id) > 0 ? data.aws_ssm_parameter.google_oauth_client_id[0].value : ""
  )
  google_oauth_client_secret = trimspace(var.google_oauth_client_secret) != "" ? var.google_oauth_client_secret : (
    length(data.aws_ssm_parameter.google_oauth_client_secret) > 0 ? data.aws_ssm_parameter.google_oauth_client_secret[0].value : ""
  )
  google_sso_enabled = var.google_sso_managed && trimspace(local.google_oauth_client_id) != "" && trimspace(local.google_oauth_client_secret) != ""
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
  function_name    = "wire-approval-cognito-pre-token"
  role             = aws_iam_role.cognito_pre_token.arn
  handler          = "index.handler"
  runtime          = "nodejs20.x"
  filename         = data.archive_file.cognito_pre_token.output_path
  source_code_hash = data.archive_file.cognito_pre_token.output_base64sha256
  timeout          = 5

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
    # nonsensitive: client_id is public; SSM/data wiring must not flip IdP drift every plan.
    client_id                     = nonsensitive(local.google_oauth_client_id)
    client_secret                 = local.google_oauth_client_secret
    authorize_scopes              = "openid email profile"
    attributes_url_add_attributes = "true"
  }

  attribute_mapping = {
    email    = "email"
    username = "sub"
  }

  lifecycle {
    prevent_destroy = true
    # Cognito fills these IdP endpoints after create; chasing them causes perpetual in-place updates.
    ignore_changes = [
      provider_details["attributes_url"],
      provider_details["authorize_url"],
      provider_details["oidc_issuer"],
      provider_details["token_request_method"],
      provider_details["token_url"],
    ]
  }
}
