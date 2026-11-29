resource "aws_cloudwatch_log_group" "state_machine" {
  name              = "/aws/vendedlogs/states/WireApprovalStateMachine"
  retention_in_days = 7
}

data "aws_iam_policy_document" "states_assume" {
  statement {
    actions = ["sts:AssumeRole"]
    principals {
      type        = "Service"
      identifiers = ["states.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "state_machine" {
  name_prefix        = "wire-approval-states-"
  assume_role_policy = data.aws_iam_policy_document.states_assume.json
}

data "aws_iam_policy_document" "state_machine" {
  statement {
    actions = ["lambda:InvokeFunction"]
    resources = [
      aws_lambda_alias.worker["score"].arn,
      aws_lambda_alias.worker["gate"].arn,
      aws_lambda_alias.worker["finalize"].arn,
      aws_lambda_alias.worker["rejection"].arn,
      aws_lambda_alias.worker["quarantine"].arn,
    ]
  }

  statement {
    actions = [
      "logs:CreateLogDelivery",
      "logs:GetLogDelivery",
      "logs:UpdateLogDelivery",
      "logs:DeleteLogDelivery",
      "logs:ListLogDeliveries",
      "logs:PutResourcePolicy",
      "logs:DescribeResourcePolicies",
      "logs:DescribeLogGroups",
    ]
    resources = ["*"]
  }

  statement {
    actions = [
      "logs:CreateLogStream",
      "logs:PutLogEvents",
    ]
    resources = ["${aws_cloudwatch_log_group.state_machine.arn}:*"]
  }
}

resource "aws_iam_role_policy" "state_machine" {
  name   = "invoke-and-log"
  role   = aws_iam_role.state_machine.id
  policy = data.aws_iam_policy_document.state_machine.json
}

resource "aws_sfn_state_machine" "wire" {
  name     = "WireApprovalStateMachine"
  type     = "STANDARD"
  role_arn = aws_iam_role.state_machine.arn

  definition = templatefile("${path.module}/asl.tftpl", {
    partition            = data.aws_partition.current.partition
    score_alias_arn      = aws_lambda_alias.worker["score"].arn
    gate_alias_arn       = aws_lambda_alias.worker["gate"].arn
    finalize_alias_arn   = aws_lambda_alias.worker["finalize"].arn
    rejection_alias_arn  = aws_lambda_alias.worker["rejection"].arn
    quarantine_alias_arn = aws_lambda_alias.worker["quarantine"].arn
  })

  logging_configuration {
    log_destination        = "${aws_cloudwatch_log_group.state_machine.arn}:*"
    include_execution_data = true
    level                  = "ERROR"
  }

  depends_on = [aws_iam_role_policy.state_machine]
}
