output "repository_urls" {
  description = "URL de cada repositorio (nombre => url)."
  value       = { for nombre, repo in aws_ecr_repository.imagen : nombre => repo.repository_url }
}
