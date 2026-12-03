output "state_bucket" {
  description = "Bucket del estado remoto."
  value       = aws_s3_bucket.estado.bucket
}

output "state_kms_key_arn" {
  description = "Llave KMS que cifra el estado."
  value       = aws_kms_key.estado.arn
}

output "github_deploy_role_arn" {
  description = "Rol para GitHub Actions: guardarlo como variable AWS_DEPLOY_ROLE_ARN del environment."
  value       = aws_iam_role.despliegue.arn
}

output "backend_config" {
  description = "Contenido de envs/demo/backend.hcl."
  value       = <<-EOT
    bucket     = "${aws_s3_bucket.estado.bucket}"
    region     = "${var.region}"
    kms_key_id = "${aws_kms_key.estado.arn}"
  EOT
}
