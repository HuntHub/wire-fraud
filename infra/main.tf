module "transfers_v2" {
  source = "./modules/transfers/v2"

  version_tag        = "v2"
  name_suffix        = "-v2"
  partition          = data.aws_partition.current.partition
  jar_s3_bucket      = local.jar_s3_bucket
  jar_s3_key         = local.jar_s3_key
  jar_hash           = local.jar_hash
  table_name         = aws_dynamodb_table.wire.name
  table_policy_arn   = aws_iam_policy.table_access.arn
  lambda_assume_json = data.aws_iam_policy_document.lambda_assume.json
  api_id             = aws_apigatewayv2_api.http.id
  api_integration_id = aws_apigatewayv2_integration.api.id
  authorization_type = local.api_jwt_authorization.authorization_type
  authorizer_id      = local.api_jwt_authorization.authorizer_id
}

module "vendors_v2" {
  source = "./modules/vendors/v2"

  version_tag        = "v2"
  api_id             = aws_apigatewayv2_api.http.id
  api_integration_id = aws_apigatewayv2_integration.api.id
  authorization_type = local.api_jwt_authorization.authorization_type
  authorizer_id      = local.api_jwt_authorization.authorizer_id
}
