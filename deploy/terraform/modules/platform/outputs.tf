output "namespace" {
  description = "Namespace de los microservicios."
  value       = kubernetes_namespace_v1.app.metadata[0].name
}

output "ingress_class_name" {
  description = "IngressClass del ALB."
  value       = var.ingress_class_name
}

output "secret_store_name" {
  description = "ClusterSecretStore de Secrets Manager."
  value       = var.secret_store_name
}

output "certificate_arn" {
  description = "Certificado que presenta el ALB."
  value       = local.certificate_arn
}

output "waf_acl_arn" {
  description = "WAF asociado al ALB (null si esta desactivado)."
  value       = try(aws_wafv2_web_acl.alb[0].arn, null)
}
