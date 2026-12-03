output "names" {
  description = "Nombre de cada secreto (clave logica => nombre en Secrets Manager)."
  value       = { for clave, secreto in aws_secretsmanager_secret.secreto : clave => secreto.name }
}

output "arns" {
  description = "ARN de cada secreto."
  value       = [for secreto in aws_secretsmanager_secret.secreto : secreto.arn]
}

output "kms_key_arn" {
  description = "Llave KMS de los secretos."
  value       = aws_kms_key.secretos.arn
}
