terraform {
  required_version = ">= 1.11"
  # El proveedor aws lo usa el modulo de la VPC (terraform-aws-modules/vpc), que fija su propia restriccion
}
