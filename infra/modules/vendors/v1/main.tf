locals {
  routes = {
    list = "GET /api/${var.version_tag}/vendors"
    post = "POST /api/${var.version_tag}/vendors/{proxy+}"
  }
}

resource "aws_apigatewayv2_route" "vendors" {
  for_each  = local.routes
  api_id    = var.api_id
  route_key = each.value
  target    = "integrations/${var.api_integration_id}"
}
