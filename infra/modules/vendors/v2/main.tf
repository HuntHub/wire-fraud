locals {
  routes = {
    list   = "GET /api/${var.version_tag}/vendors"
    create = "POST /api/${var.version_tag}/vendors"
    post   = "POST /api/${var.version_tag}/vendors/{proxy+}"
    put    = "PUT /api/${var.version_tag}/vendors/{proxy+}"
    delete = "DELETE /api/${var.version_tag}/vendors/{proxy+}"
  }
}

resource "aws_apigatewayv2_route" "vendors" {
  for_each           = local.routes
  api_id             = var.api_id
  route_key          = each.value
  target             = "integrations/${var.api_integration_id}"
  authorization_type = var.authorization_type
  authorizer_id      = var.authorization_type == "JWT" ? var.authorizer_id : null
}
