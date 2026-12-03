variable "name" {
  description = "Identificador del cluster Aurora."
  type        = string
}

variable "engine_major_version" {
  description = "Version mayor de PostgreSQL; se usa la menor mas reciente disponible."
  type        = string
  default     = "16"
}

variable "vpc_id" {
  description = "VPC del cluster."
  type        = string
}

variable "db_subnet_group_name" {
  description = "Grupo de subredes aisladas de base de datos."
  type        = string
}

variable "client_security_group_ids" {
  description = "Security groups que pueden conectarse al puerto 5432 (nombre => id)."
  type        = map(string)
}

variable "min_acu" {
  description = "Capacidad minima (ACU). 0.5 ACU = ~1 GiB de memoria."
  type        = number
  default     = 0.5
}

variable "max_acu" {
  description = "Capacidad maxima (ACU): techo del escalado vertical."
  type        = number
  default     = 4

  validation {
    condition     = var.max_acu >= 1 && var.max_acu <= 256
    error_message = "max_acu debe estar entre 1 y 256."
  }
}

variable "reader_count" {
  description = "Instancias lectoras (0 = el endpoint de lectura apunta al escritor)."
  type        = number
  default     = 0
}

variable "log_retention_days" {
  description = "Retencion de los logs de PostgreSQL."
  type        = number
  default     = 30
}

variable "logs_kms_key_arn" {
  description = "Llave KMS del grupo de logs."
  type        = string
}

variable "deletion_protection" {
  description = "Impide borrar el cluster (hay que desactivarla antes de un destroy)."
  type        = bool
  default     = true
}
