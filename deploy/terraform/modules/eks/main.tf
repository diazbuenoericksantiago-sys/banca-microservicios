# -----------------------------------------------------------------------------
# EKS Auto Mode: AWS administra el plano de datos (Karpenter, ALB, EBS, Pod Identity, DNS). Los nodos se crean
# segun los pods pendientes y se consolidan cuando sobran: escalado horizontal de nodos sin node groups.
# Secretos de Kubernetes cifrados con KMS; autenticacion solo por access entries (API).
# -----------------------------------------------------------------------------

# Excepcion documentada (docs/despliegue-aws.md): el endpoint publico existe para que el operador y CI lleguen a la
# API; se restringe por CIDR (var.public_access_cidrs) y toda llamada se autentica con IAM (access entries).
# trivy:ignore:AVD-AWS-0040
module "eks" {
  source  = "terraform-aws-modules/eks/aws"
  version = "21.30.2"

  name               = var.name
  kubernetes_version = var.kubernetes_version

  vpc_id     = var.vpc_id
  subnet_ids = var.subnet_ids

  # Endpoint publico restringido por CIDR (GitHub Actions y el operador) + privado para los nodos
  endpoint_public_access       = true
  endpoint_private_access      = true
  endpoint_public_access_cidrs = var.public_access_cidrs

  authentication_mode                      = "API"
  enable_cluster_creator_admin_permissions = true
  access_entries = {
    for nombre, arn in var.admin_role_arns : nombre => {
      principal_arn = arn
      policy_associations = {
        admin = {
          policy_arn   = "arn:${data.aws_partition.actual.partition}:eks::aws:cluster-access-policy/AmazonEKSClusterAdminPolicy"
          access_scope = { type = "cluster" }
        }
      }
    }
  }

  compute_config = {
    enabled    = true
    node_pools = ["general-purpose", "system"]
  }

  # Pod Identity (incluido en Auto Mode) reemplaza a IRSA
  enable_irsa = false

  # Los nodos de Auto Mode usan el security group del cluster; el de node groups no se necesita
  create_node_security_group = false

  # Logs del plano de control
  enabled_log_types                      = ["api", "audit", "authenticator", "controllerManager", "scheduler"]
  cloudwatch_log_group_retention_in_days = var.log_retention_days
  cloudwatch_log_group_kms_key_id        = var.logs_kms_key_arn

  deletion_protection = false
}

data "aws_partition" "actual" {}
