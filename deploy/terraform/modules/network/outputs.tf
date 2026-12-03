output "vpc_id" {
  description = "Id de la VPC."
  value       = module.vpc.vpc_id
}

output "vpc_cidr" {
  description = "CIDR de la VPC."
  value       = module.vpc.vpc_cidr_block
}

output "private_subnet_ids" {
  description = "Subredes privadas (nodos, pods y MSK)."
  value       = module.vpc.private_subnets
}

output "private_subnet_cidrs" {
  description = "CIDR de las subredes privadas."
  value       = module.vpc.private_subnets_cidr_blocks
}

output "public_subnet_cidrs" {
  description = "CIDR de las subredes publicas (ALB)."
  value       = module.vpc.public_subnets_cidr_blocks
}

output "database_subnet_group_name" {
  description = "Grupo de subredes para Aurora."
  value       = module.vpc.database_subnet_group_name
}
