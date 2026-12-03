variable "name" {
  description = "Nombre de la VPC."
  type        = string
}

variable "cidr" {
  description = "Bloque CIDR de la VPC (/16)."
  type        = string
}

variable "azs" {
  description = "Zonas de disponibilidad (2 o mas)."
  type        = list(string)

  validation {
    condition     = length(var.azs) >= 2
    error_message = "Se necesitan al menos 2 zonas (Aurora, MSK y el ALB lo exigen)."
  }
}

variable "log_retention_days" {
  description = "Retencion de los flow logs en CloudWatch."
  type        = number
  default     = 30
}

variable "logs_kms_key_arn" {
  description = "Llave KMS para cifrar los grupos de logs."
  type        = string
}
