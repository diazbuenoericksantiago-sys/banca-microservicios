output "cluster_name" {
  description = "Cluster EKS (aws eks update-kubeconfig --name ...)."
  value       = module.eks.cluster_name
}

output "namespace" {
  description = "Namespace de los microservicios."
  value       = module.platform.namespace
}

output "ecr_repositories" {
  description = "Repositorios de imagenes por servicio."
  value       = module.ecr.repository_urls
}

output "aurora_writer_endpoint" {
  description = "Endpoint del escritor de Aurora."
  value       = module.aurora.writer_endpoint
}

output "msk_bootstrap_brokers" {
  description = "Brokers de MSK (TLS + IAM)."
  value       = module.msk.bootstrap_brokers_iam
}

output "secret_names" {
  description = "Secretos de la aplicacion en Secrets Manager."
  value       = module.secrets.names
}

output "admin_secret_name" {
  description = "Secreto con la contrasena del operador admin (aws secretsmanager get-secret-value --secret-id ...)."
  value       = module.secrets.names["admin"]
}

output "helm_values" {
  description = "Valores de Helm por servicio, propios de este entorno (YAML)."
  value       = { for nombre, valores in local.helm_values : nombre => yamlencode(valores) }
}
