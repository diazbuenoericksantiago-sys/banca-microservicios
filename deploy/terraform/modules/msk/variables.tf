variable "name" {
  description = "Nombre del cluster MSK."
  type        = string
}

variable "kafka_versions" {
  description = "Versiones de Kafka aceptables, en orden de preferencia."
  type        = list(string)
  default     = ["3.9.x", "3.8.x"]
}

variable "vpc_id" {
  description = "VPC del cluster."
  type        = string
}

variable "subnet_ids" {
  description = "Subredes privadas, una por zona."
  type        = list(string)
}

variable "client_security_group_ids" {
  description = "Security groups que pueden conectarse a Kafka (nombre => id)."
  type        = map(string)
}

variable "broker_count" {
  description = "Brokers (multiplo de las zonas usadas)."
  type        = number
  default     = 2

  validation {
    condition     = var.broker_count >= 2
    error_message = "Se necesitan al menos 2 brokers para replicar los topicos."
  }
}

variable "instance_type" {
  description = "Tipo de instancia de los brokers: escalado vertical de Kafka."
  type        = string
  default     = "kafka.t3.small"
}

variable "volume_size_gb" {
  description = "Almacenamiento EBS por broker (GiB)."
  type        = number
  default     = 20
}

variable "log_retention_days" {
  description = "Retencion de los logs de los brokers."
  type        = number
  default     = 30
}

variable "logs_kms_key_arn" {
  description = "Llave KMS del grupo de logs."
  type        = string
}
