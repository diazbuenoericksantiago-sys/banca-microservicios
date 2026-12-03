variable "region" {
  description = "Region de AWS."
  type        = string
  default     = "us-east-1"
}

variable "project" {
  description = "Prefijo de los recursos."
  type        = string
  default     = "banca"
}

variable "environment" {
  description = "Nombre del entorno."
  type        = string
  default     = "demo"
}

variable "namespace" {
  description = "Namespace de Kubernetes de los microservicios."
  type        = string
  default     = "banca"
}

variable "vpc_cidr" {
  description = "CIDR de la VPC."
  type        = string
  default     = "10.40.0.0/16"
}

variable "kubernetes_version" {
  description = "Version de Kubernetes del cluster."
  type        = string
  default     = "1.36"
}

variable "api_public_cidrs" {
  description = "CIDR con acceso al endpoint publico de la API de Kubernetes (operador y runners de CI). La autenticacion sigue siendo IAM."
  type        = list(string)

  validation {
    condition     = length(var.api_public_cidrs) > 0 && alltrue([for c in var.api_public_cidrs : can(cidrhost(c, 0))])
    error_message = "Indica al menos un CIDR valido (p. ej. la IP publica del operador con /32)."
  }
}

variable "cluster_admin_role_arns" {
  description = "Roles adicionales con acceso de administrador al cluster (nombre => ARN), p. ej. el rol de GitHub Actions si el cluster lo crea otra identidad."
  type        = map(string)
  default     = {}
}

variable "alb_inbound_cidrs" {
  description = "CIDR que pueden llegar al ALB por HTTPS."
  type        = list(string)
  default     = ["0.0.0.0/0"]
}

variable "certificate_arn" {
  description = "Certificado de ACM del ALB. Null = autofirmado importado."
  type        = string
  default     = null
}

variable "enable_waf" {
  description = "WAF con reglas administradas y limite por IP delante del ALB (~USD 6/mes + peticiones)."
  type        = bool
  default     = false
}

variable "aurora_min_acu" {
  description = "Capacidad minima de Aurora Serverless v2."
  type        = number
  default     = 0.5
}

variable "aurora_max_acu" {
  description = "Capacidad maxima de Aurora Serverless v2 (escalado vertical)."
  type        = number
  default     = 4
}

variable "aurora_reader_count" {
  description = "Lectores de Aurora para el pool de lectura de cuenta-service."
  type        = number
  default     = 0
}

variable "aurora_deletion_protection" {
  description = "Proteccion contra borrado de Aurora. destroy.yml la pone en false antes de destruir."
  type        = bool
  default     = true
}

variable "msk_instance_type" {
  description = "Tipo de instancia de los brokers de MSK."
  type        = string
  default     = "kafka.t3.small"
}

variable "log_retention_days" {
  description = "Retencion de los logs en CloudWatch."
  type        = number
  default     = 7
}
