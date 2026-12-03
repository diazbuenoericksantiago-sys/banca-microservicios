# -----------------------------------------------------------------------------
# Red: VPC en 2 zonas con subredes publicas (ALB), privadas (nodos y MSK) y de base de datos (sin ruta a
# internet). Un solo NAT para contener el costo de la demo; en produccion, uno por zona.
# -----------------------------------------------------------------------------

locals {
  # /20 privadas (pods con IP de la VPC), /24 publicas y de base de datos
  privadas      = [for i, _ in var.azs : cidrsubnet(var.cidr, 4, i)]
  publicas      = [for i, _ in var.azs : cidrsubnet(var.cidr, 8, 48 + i)]
  base_de_datos = [for i, _ in var.azs : cidrsubnet(var.cidr, 8, 52 + i)]
}

module "vpc" {
  source  = "terraform-aws-modules/vpc/aws"
  version = "6.9.0"

  name = var.name
  cidr = var.cidr
  azs  = var.azs

  private_subnets  = local.privadas
  public_subnets   = local.publicas
  database_subnets = local.base_de_datos

  enable_nat_gateway      = true
  single_nat_gateway      = true
  enable_dns_hostnames    = true
  enable_dns_support      = true
  map_public_ip_on_launch = false

  create_database_subnet_group           = true
  create_database_subnet_route_table     = true
  create_database_internet_gateway_route = false
  create_database_nat_gateway_route      = false

  # El security group por defecto queda sin reglas
  manage_default_security_group  = true
  default_security_group_ingress = []
  default_security_group_egress  = []

  # Flow logs de la VPC (trafico aceptado y rechazado)
  enable_flow_log                                 = true
  create_flow_log_cloudwatch_log_group            = true
  create_flow_log_cloudwatch_iam_role             = true
  flow_log_max_aggregation_interval               = 60
  flow_log_cloudwatch_log_group_retention_in_days = var.log_retention_days
  flow_log_cloudwatch_log_group_kms_key_id        = var.logs_kms_key_arn

  # Descubrimiento de subredes por el ALB de EKS Auto Mode
  public_subnet_tags = {
    "kubernetes.io/role/elb" = 1
  }
  private_subnet_tags = {
    "kubernetes.io/role/internal-elb" = 1
  }
}
