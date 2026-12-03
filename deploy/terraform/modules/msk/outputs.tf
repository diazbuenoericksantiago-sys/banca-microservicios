output "bootstrap_brokers_iam" {
  description = "Brokers del listener TLS + IAM (puerto 9098)."
  value       = aws_msk_cluster.kafka.bootstrap_brokers_sasl_iam
}

output "cluster_arn" {
  description = "ARN del cluster."
  value       = aws_msk_cluster.kafka.arn
}

output "cluster_name" {
  description = "Nombre del cluster."
  value       = aws_msk_cluster.kafka.cluster_name
}

output "cluster_uuid" {
  description = "UUID del cluster (forma parte de los ARN de topicos y grupos)."
  value       = aws_msk_cluster.kafka.cluster_uuid
}

output "replication_factor" {
  description = "Factor de replicacion para los topicos que crean los servicios."
  value       = var.broker_count
}
