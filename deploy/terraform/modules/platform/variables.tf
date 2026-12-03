variable "name" {
  description = "Prefijo de los recursos (p. ej. banca-demo)."
  type        = string
}

variable "cluster_name" {
  description = "Cluster EKS."
  type        = string
}

variable "namespace" {
  description = "Namespace de los microservicios."
  type        = string
  default     = "banca"
}

variable "chart_versions" {
  description = "Versiones fijadas de los charts de terceros."
  type = object({
    metrics_server   = string
    vpa              = string
    external_secrets = string
  })
  default = {
    metrics_server   = "3.14.0"
    vpa              = "5.2.1"
    external_secrets = "2.15.0"
  }
}

variable "secret_store_name" {
  description = "Nombre del ClusterSecretStore de Secrets Manager."
  type        = string
  default     = "aws-secrets-manager"
}

variable "secret_arns" {
  description = "Secretos de la aplicacion que External Secrets puede leer."
  type        = list(string)
}

variable "secret_kms_key_arns" {
  description = "Llaves KMS de esos secretos (incluida la del secreto maestro de Aurora)."
  type        = list(string)
}

variable "db_master_secret_arn" {
  description = "Secreto maestro de Aurora (administrado por RDS)."
  type        = string
}

variable "db_writer_endpoint" {
  description = "Endpoint del escritor de Aurora."
  type        = string
}

variable "db_port" {
  description = "Puerto de Aurora."
  type        = number
  default     = 5432
}

variable "db_services" {
  description = "Base y secreto de credenciales de cada servicio."
  type = list(object({
    name     = string
    database = string
    secret   = string
  }))
}

variable "db_bootstrap_image" {
  description = "Imagen con psql para el Job que crea bases y usuarios."
  type        = string
  default     = "postgres:16-alpine"
}

variable "ingress_class_name" {
  description = "IngressClass del ALB que comparten los servicios."
  type        = string
  default     = "banca-alb"
}

variable "alb_inbound_cidrs" {
  description = "CIDR que pueden llegar al ALB (HTTPS)."
  type        = list(string)
}

variable "certificate_arn" {
  description = "Certificado de ACM para el ALB. Null = se importa uno autofirmado."
  type        = string
  default     = null
}

variable "self_signed_common_name" {
  description = "Nombre del certificado autofirmado."
  type        = string
  default     = "banca-demo.local"
}

variable "enable_waf" {
  description = "Crea un WAF con reglas administradas y limite por IP para el ALB."
  type        = bool
  default     = false
}

variable "waf_rate_limit_per_5min" {
  description = "Peticiones por IP cada 5 minutos antes de bloquear (WAF)."
  type        = number
  default     = 3000
}

variable "node_pool" {
  description = "NodePool Graviton para los microservicios."
  type = object({
    capacity_types = list(string)
    cpu_limit      = number
    memory_limit   = string
  })
  default = {
    capacity_types = ["spot", "on-demand"]
    cpu_limit      = 16
    memory_limit   = "64Gi"
  }
}

variable "log_retention_days" {
  description = "Retencion de los logs del WAF."
  type        = number
  default     = 30
}

variable "logs_kms_key_arn" {
  description = "Llave KMS de los grupos de logs."
  type        = string
}
