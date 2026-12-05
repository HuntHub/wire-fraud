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
