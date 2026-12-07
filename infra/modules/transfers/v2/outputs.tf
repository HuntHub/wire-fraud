output "state_machine_arn" {
  value = aws_sfn_state_machine.wire.arn
}

output "state_machine_name" {
  value = aws_sfn_state_machine.wire.name
}

output "worker_function_names" {
  value = { for key, fn in aws_lambda_function.worker : key => fn.function_name }
}
