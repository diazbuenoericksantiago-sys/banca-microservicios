output "writer_endpoint" {
  description = "Endpoint del escritor."
  value       = aws_rds_cluster.aurora.endpoint
}

output "reader_endpoint" {
  description = "Endpoint de lectura (balancea entre lectores; sin lectores, resuelve al escritor)."
  value       = aws_rds_cluster.aurora.reader_endpoint
}

output "port" {
  description = "Puerto de PostgreSQL."
  value       = aws_rds_cluster.aurora.port
}

output "master_user_secret_arn" {
  description = "Secreto (administrado por RDS) con el usuario y la contrasena maestros."
  value       = aws_rds_cluster.aurora.master_user_secret[0].secret_arn
}

output "kms_key_arn" {
  description = "Llave KMS de Aurora (tambien cifra el secreto maestro)."
  value       = aws_kms_key.aurora.arn
}
