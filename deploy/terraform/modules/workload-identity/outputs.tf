output "role_arn" {
  description = "ARN del rol del workload."
  value       = aws_iam_role.workload.arn
}
