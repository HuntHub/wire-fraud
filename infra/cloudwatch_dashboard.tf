locals {
  dashboard_region = data.aws_region.current.name

  # Worker error series from transfers/v2, plus the platform archiver.
  dashboard_worker_error_metrics = concat(
    [
      for key, name in module.transfers_v2.worker_function_names :
      ["AWS/Lambda", "Errors", "FunctionName", name, { label = key }]
    ],
    [
      ["AWS/Lambda", "Errors", "FunctionName", aws_lambda_function.archiver.function_name, { label = "archiver" }],
    ],
  )
}

resource "aws_cloudwatch_dashboard" "desk" {
  dashboard_name = "wire-approval-desk"

  dashboard_body = jsonencode({
    widgets = [
      {
        type   = "text"
        x      = 0
        y      = 0
        width  = 24
        height = 2
        properties = {
          markdown = join("\n", [
            "# Wire Desk ops",
            "API `${aws_apigatewayv2_api.http.api_endpoint}` · Desk https://${aws_cloudfront_distribution.desk.domain_name}",
            "Free-tier friendly custom dashboard (API, Lambdas, Step Functions, DynamoDB, CloudFront).",
          ])
        }
      },
      {
        type   = "metric"
        x      = 0
        y      = 2
        width  = 12
        height = 6
        properties = {
          title  = "HTTP API — traffic & errors"
          region = local.dashboard_region
          view   = "timeSeries"
          period = 60
          stat   = "Sum"
          metrics = [
            ["AWS/ApiGateway", "Count", "ApiId", aws_apigatewayv2_api.http.id, { label = "Requests" }],
            [".", "4xx", ".", ".", { label = "4xx" }],
            [".", "5xx", ".", ".", { label = "5xx" }],
          ]
        }
      },
      {
        type   = "metric"
        x      = 12
        y      = 2
        width  = 12
        height = 6
        properties = {
          title  = "HTTP API — latency (ms)"
          region = local.dashboard_region
          view   = "timeSeries"
          period = 60
          metrics = [
            ["AWS/ApiGateway", "Latency", "ApiId", aws_apigatewayv2_api.http.id, { stat = "Average", label = "Latency avg" }],
            [".", "Latency", ".", ".", { stat = "p95", label = "Latency p95" }],
            [".", "IntegrationLatency", ".", ".", { stat = "Average", label = "Integration avg" }],
          ]
        }
      },
      {
        type   = "metric"
        x      = 0
        y      = 8
        width  = 12
        height = 6
        properties = {
          title  = "API Lambda — invocations & faults"
          region = local.dashboard_region
          view   = "timeSeries"
          period = 60
          metrics = [
            ["AWS/Lambda", "Invocations", "FunctionName", aws_lambda_function.api.function_name, { stat = "Sum" }],
            [".", "Errors", ".", ".", { stat = "Sum" }],
            [".", "Throttles", ".", ".", { stat = "Sum" }],
            [".", "ConcurrentExecutions", ".", ".", { stat = "Maximum" }],
          ]
        }
      },
      {
        type   = "metric"
        x      = 12
        y      = 8
        width  = 12
        height = 6
        properties = {
          title  = "API Lambda — duration (ms)"
          region = local.dashboard_region
          view   = "timeSeries"
          period = 60
          metrics = [
            ["AWS/Lambda", "Duration", "FunctionName", aws_lambda_function.api.function_name, { stat = "Average", label = "avg" }],
            [".", "Duration", ".", ".", { stat = "p95", label = "p95" }],
            [".", "Duration", ".", ".", { stat = "Maximum", label = "max" }],
          ]
        }
      },
      {
        type   = "metric"
        x      = 0
        y      = 14
        width  = 12
        height = 6
        properties = {
          title   = "Transfer workers — errors"
          region  = local.dashboard_region
          view    = "timeSeries"
          period  = 60
          stat    = "Sum"
          metrics = local.dashboard_worker_error_metrics
        }
      },
      {
        type   = "metric"
        x      = 12
        y      = 14
        width  = 12
        height = 6
        properties = {
          title  = "Step Functions — executions"
          region = local.dashboard_region
          view   = "timeSeries"
          period = 60
          stat   = "Sum"
          metrics = [
            ["AWS/States", "ExecutionsSucceeded", "StateMachineArn", module.transfers_v2.state_machine_arn, { label = "Succeeded" }],
            [".", "ExecutionsFailed", ".", ".", { label = "Failed" }],
            [".", "ExecutionsTimedOut", ".", ".", { label = "TimedOut" }],
            [".", "ExecutionsAborted", ".", ".", { label = "Aborted" }],
          ]
        }
      },
      {
        type   = "metric"
        x      = 0
        y      = 20
        width  = 12
        height = 6
        properties = {
          title  = "DynamoDB — errors & throttles"
          region = local.dashboard_region
          view   = "timeSeries"
          period = 60
          stat   = "Sum"
          metrics = [
            ["AWS/DynamoDB", "UserErrors", "TableName", aws_dynamodb_table.wire.name],
            [".", "SystemErrors", ".", "."],
            [".", "ThrottledRequests", ".", "."],
            [".", "ReadThrottleEvents", ".", "."],
            [".", "WriteThrottleEvents", ".", "."],
          ]
        }
      },
      {
        type   = "metric"
        x      = 12
        y      = 20
        width  = 12
        height = 6
        properties = {
          title  = "CloudFront desk — requests & errors"
          region = "us-east-1"
          view   = "timeSeries"
          period = 60
          metrics = [
            ["AWS/CloudFront", "Requests", "Region", "Global", "DistributionId", aws_cloudfront_distribution.desk.id, { stat = "Sum", label = "Requests" }],
            [".", "4xxErrorRate", ".", ".", ".", ".", { stat = "Average", label = "4xx %" }],
            [".", "5xxErrorRate", ".", ".", ".", ".", { stat = "Average", label = "5xx %" }],
          ]
        }
      },
    ]
  })
}
