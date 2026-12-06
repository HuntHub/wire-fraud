output "api_url" {
  description = "HTTP API base URL. Set this as VITE_API_BASE_URL."
  value       = aws_apigatewayv2_api.http.api_endpoint
}

output "table_name" {
  value = aws_dynamodb_table.wire.name
}

output "audit_bucket_name" {
  value = aws_s3_bucket.audit.bucket
}

output "state_machine_arn" {
  value = module.transfers_v2.state_machine_arn
}

output "desk_url" {
  description = "CloudFront URL for the Wire Desk SPA."
  value       = "https://${aws_cloudfront_distribution.desk.domain_name}"
}

output "desk_bucket_name" {
  value = aws_s3_bucket.desk.bucket
}

output "desk_distribution_id" {
  value = aws_cloudfront_distribution.desk.id
}

output "cognito_user_pool_id" {
  value = aws_cognito_user_pool.desk.id
}

output "cognito_client_id" {
  value = aws_cognito_user_pool_client.desk.id
}

output "cognito_hosted_ui_domain" {
  value = local.cognito_hosted_ui_domain
}

output "cognito_operator_username" {
  value = var.desk_operator_username
}

output "cognito_persona_usernames" {
  description = "Demo Cognito users (role from role_* group). Temporary password matches desk_operator_temporary_password."
  value       = sort(keys(aws_cognito_user.persona))
}

output "google_sso_enabled" {
  description = "True when Google IdP credentials were provided to Terraform."
  value       = nonsensitive(local.google_sso_enabled)
}

output "google_sso_redirect_uri" {
  description = "Authorize this exact URI on the Google OAuth web client."
  value       = "https://${local.cognito_hosted_ui_domain}/oauth2/idpresponse"
}

output "invite_hmac_secret" {
  description = "HMAC secret for ./scripts/mint-desk-invite (sensitive)."
  value       = random_password.invite_hmac.result
  sensitive   = true
}
