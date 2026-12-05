variable "desk_operator_username" {
  description = "Cognito username for the shared desk operator (demo login)."
  type        = string
  default     = "desk-operator"
}

variable "desk_operator_temporary_password" {
  description = "Temporary Cognito password for desk-operator (change on first Hosted UI login)."
  type        = string
  sensitive   = true
  default     = "ChangeMe-WireDesk-1!"
}

resource "aws_cognito_user_pool" "desk" {
  name = "wire-approval-desk"

  username_attributes      = []
  auto_verified_attributes = []

  password_policy {
    minimum_length    = 12
    require_lowercase = true
    require_numbers   = true
    require_symbols   = true
    require_uppercase = true
  }

  admin_create_user_config {
    allow_admin_create_user_only = true
  }

  schema {
    name                = "email"
    attribute_data_type = "String"
    mutable             = true
    required            = false
  }

  lambda_config {
    pre_token_generation_config {
      lambda_arn     = aws_lambda_function.cognito_pre_token.arn
      lambda_version = "V2_0"
    }
  }

  # Cognito forbids changing/removing schema after create; ignore provider drift on this block.
  lifecycle {
    ignore_changes = [schema]
  }
}

resource "aws_cognito_user_pool_domain" "desk" {
  domain       = "wire-approval-${data.aws_caller_identity.current.account_id}"
  user_pool_id = aws_cognito_user_pool.desk.id
}

resource "aws_cognito_user_pool_client" "desk" {
  name         = "wire-approval-desk-spa"
  user_pool_id = aws_cognito_user_pool.desk.id

  generate_secret                      = false
  allowed_oauth_flows_user_pool_client = true
  allowed_oauth_flows                  = ["code"]
  allowed_oauth_scopes                 = ["openid", "email", "profile"]
  supported_identity_providers         = local.google_sso_enabled ? ["COGNITO", "Google"] : ["COGNITO"]
  callback_urls = [
    "https://${aws_cloudfront_distribution.desk.domain_name}/",
    "http://127.0.0.1:5173/",
    "http://localhost:5173/",
  ]
  logout_urls = [
    "https://${aws_cloudfront_distribution.desk.domain_name}/",
    "http://127.0.0.1:5173/",
    "http://localhost:5173/",
  ]
  explicit_auth_flows = [
    "ALLOW_REFRESH_TOKEN_AUTH",
    "ALLOW_USER_SRP_AUTH",
    "ALLOW_USER_PASSWORD_AUTH",
  ]
  prevent_user_existence_errors = "ENABLED"

  depends_on = [aws_cognito_identity_provider.google]
}

resource "aws_cognito_user" "desk_operator" {
  user_pool_id = aws_cognito_user_pool.desk.id
  username     = var.desk_operator_username

  temporary_password = var.desk_operator_temporary_password
  message_action     = "SUPPRESS"

  attributes = {
    email          = "desk-operator@example.com"
    email_verified = "true"
  }
}

resource "aws_cognito_user_group" "tenant_northstar" {
  name         = "tenant_northstar"
  user_pool_id = aws_cognito_user_pool.desk.id
  description  = "Desk tenant allow-list: northstar"
}

resource "aws_cognito_user_group" "tenant_harbor" {
  name         = "tenant_harbor"
  user_pool_id = aws_cognito_user_pool.desk.id
  description  = "Desk tenant allow-list: harbor"
}

resource "aws_cognito_user_in_group" "desk_operator_northstar" {
  user_pool_id = aws_cognito_user_pool.desk.id
  group_name   = aws_cognito_user_group.tenant_northstar.name
  username     = aws_cognito_user.desk_operator.username
}

resource "aws_cognito_user_in_group" "desk_operator_harbor" {
  user_pool_id = aws_cognito_user_pool.desk.id
  group_name   = aws_cognito_user_group.tenant_harbor.name
  username     = aws_cognito_user.desk_operator.username
}

locals {
  desk_role_groups = {
    SUBMITTER        = "Submits wires"
    CALLBACK_OFFICER = "Calls the number on file"
    FINANCE_MANAGER  = "First signature"
    CONTROLLER       = "Controller signature"
    VP_FINANCE       = "High-risk second signature"
  }

  desk_personas = {
    alice = { role = "SUBMITTER", email = "alice@example.com" }
    bob   = { role = "CALLBACK_OFFICER", email = "bob@example.com" }
    carol = { role = "FINANCE_MANAGER", email = "carol@example.com" }
    dave  = { role = "CONTROLLER", email = "dave@example.com" }
    eve   = { role = "VP_FINANCE", email = "eve@example.com" }
  }
}

resource "aws_cognito_user_group" "role" {
  for_each     = local.desk_role_groups
  name         = "role_${each.key}"
  user_pool_id = aws_cognito_user_pool.desk.id
  description  = "Desk role allow-list: ${each.key} — ${each.value}"
}

resource "aws_cognito_user_in_group" "desk_operator_role" {
  user_pool_id = aws_cognito_user_pool.desk.id
  group_name   = aws_cognito_user_group.role["CONTROLLER"].name
  username     = aws_cognito_user.desk_operator.username
}

resource "aws_cognito_user" "persona" {
  for_each = local.desk_personas

  user_pool_id       = aws_cognito_user_pool.desk.id
  username           = each.key
  temporary_password = var.desk_operator_temporary_password
  message_action     = "SUPPRESS"

  attributes = {
    email          = each.value.email
    email_verified = "true"
  }
}

resource "aws_cognito_user_in_group" "persona_northstar" {
  for_each     = local.desk_personas
  user_pool_id = aws_cognito_user_pool.desk.id
  group_name   = aws_cognito_user_group.tenant_northstar.name
  username     = aws_cognito_user.persona[each.key].username
}

resource "aws_cognito_user_in_group" "persona_harbor" {
  for_each     = local.desk_personas
  user_pool_id = aws_cognito_user_pool.desk.id
  group_name   = aws_cognito_user_group.tenant_harbor.name
  username     = aws_cognito_user.persona[each.key].username
}

resource "aws_cognito_user_in_group" "persona_role" {
  for_each     = local.desk_personas
  user_pool_id = aws_cognito_user_pool.desk.id
  group_name   = aws_cognito_user_group.role[each.value.role].name
  username     = aws_cognito_user.persona[each.key].username
}

# Hosted UI + live drive need a permanent password (temporary forces a change challenge).
resource "terraform_data" "persona_permanent_password" {
  for_each = local.desk_personas

  input = {
    pool = aws_cognito_user_pool.desk.id
    user = aws_cognito_user.persona[each.key].username
  }

  provisioner "local-exec" {
    interpreter = ["/bin/bash", "-c"]
    command     = <<-EOT
      aws cognito-idp admin-set-user-password \
        --user-pool-id '${aws_cognito_user_pool.desk.id}' \
        --username '${each.key}' \
        --password "$COGNITO_DEMO_PASSWORD" \
        --permanent
    EOT
    environment = {
      COGNITO_DEMO_PASSWORD = var.desk_operator_temporary_password
    }
  }
}

resource "terraform_data" "desk_operator_permanent_password" {
  input = {
    pool = aws_cognito_user_pool.desk.id
    user = aws_cognito_user.desk_operator.username
  }

  provisioner "local-exec" {
    interpreter = ["/bin/bash", "-c"]
    command     = <<-EOT
      aws cognito-idp admin-set-user-password \
        --user-pool-id '${aws_cognito_user_pool.desk.id}' \
        --username '${var.desk_operator_username}' \
        --password "$COGNITO_DEMO_PASSWORD" \
        --permanent
    EOT
    environment = {
      COGNITO_DEMO_PASSWORD = var.desk_operator_temporary_password
    }
  }
}

resource "aws_apigatewayv2_authorizer" "cognito" {
  api_id           = aws_apigatewayv2_api.http.id
  authorizer_type  = "JWT"
  identity_sources = ["$request.header.Authorization"]
  name             = "cognito-jwt"

  jwt_configuration {
    audience = [aws_cognito_user_pool_client.desk.id]
    issuer   = "https://cognito-idp.${data.aws_region.current.name}.amazonaws.com/${aws_cognito_user_pool.desk.id}"
  }
}

locals {
  cognito_hosted_ui_domain = "${aws_cognito_user_pool_domain.desk.domain}.auth.${data.aws_region.current.name}.amazoncognito.com"
  api_jwt_authorization = {
    authorization_type = "JWT"
    authorizer_id      = aws_apigatewayv2_authorizer.cognito.id
  }
}
