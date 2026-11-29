moved {
  from = aws_iam_role.worker["archiver"]
  to   = aws_iam_role.archiver
}

moved {
  from = aws_iam_role_policy_attachment.worker_logs["archiver"]
  to   = aws_iam_role_policy_attachment.archiver_logs
}

moved {
  from = aws_lambda_function.worker["archiver"]
  to   = aws_lambda_function.archiver
}

moved {
  from = aws_lambda_alias.worker["archiver"]
  to   = aws_lambda_alias.archiver
}

moved {
  from = aws_iam_role.worker["score"]
  to   = module.transfers_v1.aws_iam_role.worker["score"]
}

moved {
  from = aws_iam_role.worker["gate"]
  to   = module.transfers_v1.aws_iam_role.worker["gate"]
}

moved {
  from = aws_iam_role.worker["finalize"]
  to   = module.transfers_v1.aws_iam_role.worker["finalize"]
}

moved {
  from = aws_iam_role.worker["rejection"]
  to   = module.transfers_v1.aws_iam_role.worker["rejection"]
}

moved {
  from = aws_iam_role.worker["quarantine"]
  to   = module.transfers_v1.aws_iam_role.worker["quarantine"]
}

moved {
  from = aws_iam_role_policy_attachment.worker_logs["score"]
  to   = module.transfers_v1.aws_iam_role_policy_attachment.worker_logs["score"]
}

moved {
  from = aws_iam_role_policy_attachment.worker_logs["gate"]
  to   = module.transfers_v1.aws_iam_role_policy_attachment.worker_logs["gate"]
}

moved {
  from = aws_iam_role_policy_attachment.worker_logs["finalize"]
  to   = module.transfers_v1.aws_iam_role_policy_attachment.worker_logs["finalize"]
}

moved {
  from = aws_iam_role_policy_attachment.worker_logs["rejection"]
  to   = module.transfers_v1.aws_iam_role_policy_attachment.worker_logs["rejection"]
}

moved {
  from = aws_iam_role_policy_attachment.worker_logs["quarantine"]
  to   = module.transfers_v1.aws_iam_role_policy_attachment.worker_logs["quarantine"]
}

moved {
  from = aws_iam_role_policy_attachment.worker_table["score"]
  to   = module.transfers_v1.aws_iam_role_policy_attachment.worker_table["score"]
}

moved {
  from = aws_iam_role_policy_attachment.worker_table["gate"]
  to   = module.transfers_v1.aws_iam_role_policy_attachment.worker_table["gate"]
}

moved {
  from = aws_iam_role_policy_attachment.worker_table["finalize"]
  to   = module.transfers_v1.aws_iam_role_policy_attachment.worker_table["finalize"]
}

moved {
  from = aws_iam_role_policy_attachment.worker_table["rejection"]
  to   = module.transfers_v1.aws_iam_role_policy_attachment.worker_table["rejection"]
}

moved {
  from = aws_iam_role_policy_attachment.worker_table["quarantine"]
  to   = module.transfers_v1.aws_iam_role_policy_attachment.worker_table["quarantine"]
}

moved {
  from = aws_lambda_function.worker["score"]
  to   = module.transfers_v1.aws_lambda_function.worker["score"]
}

moved {
  from = aws_lambda_function.worker["gate"]
  to   = module.transfers_v1.aws_lambda_function.worker["gate"]
}

moved {
  from = aws_lambda_function.worker["finalize"]
  to   = module.transfers_v1.aws_lambda_function.worker["finalize"]
}

moved {
  from = aws_lambda_function.worker["rejection"]
  to   = module.transfers_v1.aws_lambda_function.worker["rejection"]
}

moved {
  from = aws_lambda_function.worker["quarantine"]
  to   = module.transfers_v1.aws_lambda_function.worker["quarantine"]
}

moved {
  from = aws_lambda_alias.worker["score"]
  to   = module.transfers_v1.aws_lambda_alias.worker["score"]
}

moved {
  from = aws_lambda_alias.worker["gate"]
  to   = module.transfers_v1.aws_lambda_alias.worker["gate"]
}

moved {
  from = aws_lambda_alias.worker["finalize"]
  to   = module.transfers_v1.aws_lambda_alias.worker["finalize"]
}

moved {
  from = aws_lambda_alias.worker["rejection"]
  to   = module.transfers_v1.aws_lambda_alias.worker["rejection"]
}

moved {
  from = aws_lambda_alias.worker["quarantine"]
  to   = module.transfers_v1.aws_lambda_alias.worker["quarantine"]
}

moved {
  from = aws_cloudwatch_log_group.state_machine
  to   = module.transfers_v1.aws_cloudwatch_log_group.state_machine
}

moved {
  from = aws_iam_role.state_machine
  to   = module.transfers_v1.aws_iam_role.state_machine
}

moved {
  from = aws_iam_role_policy.state_machine
  to   = module.transfers_v1.aws_iam_role_policy.state_machine
}

moved {
  from = aws_sfn_state_machine.wire
  to   = module.transfers_v1.aws_sfn_state_machine.wire
}
