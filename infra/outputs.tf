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
  value = module.transfers_v1.state_machine_arn
}
