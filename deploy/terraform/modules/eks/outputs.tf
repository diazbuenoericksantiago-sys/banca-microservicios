output "cluster_name" {
  description = "Nombre del cluster."
  value       = module.eks.cluster_name
}

output "cluster_endpoint" {
  description = "Endpoint de la API de Kubernetes."
  value       = module.eks.cluster_endpoint
}

output "cluster_certificate_authority_data" {
  description = "CA del cluster (base64)."
  value       = module.eks.cluster_certificate_authority_data
}

output "cluster_security_group_id" {
  description = "Security group del cluster, que usan los nodos de Auto Mode."
  value       = module.eks.cluster_primary_security_group_id
}
