variable "name" {
  description = "Nombre del cluster."
  type        = string
}

variable "kubernetes_version" {
  description = "Version de Kubernetes (con soporte estandar en EKS)."
  type        = string
}

variable "vpc_id" {
  description = "VPC del cluster."
  type        = string
}

variable "subnet_ids" {
  description = "Subredes privadas para nodos y plano de control."
  type        = list(string)
}

variable "public_access_cidrs" {
  description = "CIDR que pueden llegar al endpoint publico de la API de Kubernetes."
  type        = list(string)
}

variable "admin_role_arns" {
  description = "Roles IAM con acceso de administrador al cluster, ademas de quien lo crea (nombre => ARN)."
  type        = map(string)
  default     = {}
}

variable "log_retention_days" {
  description = "Retencion de los logs del plano de control."
  type        = number
  default     = 30
}

variable "logs_kms_key_arn" {
  description = "Llave KMS para el grupo de logs del plano de control."
  type        = string
}
