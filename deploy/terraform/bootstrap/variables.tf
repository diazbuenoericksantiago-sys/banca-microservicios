variable "region" {
  description = "Region de AWS donde viven el estado y el entorno demo."
  type        = string
  default     = "us-east-1"
}

variable "project" {
  description = "Prefijo de los recursos."
  type        = string
  default     = "banca"
}

variable "github_repository" {
  description = "Repositorio (propietario/nombre) autorizado a asumir el rol de despliegue."
  type        = string
  default     = "diazbuenoericksantiago-sys/banca-microservicios"
}

variable "github_environment" {
  description = "Environment de GitHub (con revisores obligatorios) que puede desplegar."
  type        = string
  default     = "demo"
}

variable "monthly_budget_usd" {
  description = "Presupuesto mensual en USD; avisa al 50, 80 y 100 % (real) y al 100 % (pronostico)."
  type        = number
  default     = 60
}

variable "alert_emails" {
  description = "Correos que reciben las alertas del presupuesto."
  type        = list(string)

  validation {
    condition     = length(var.alert_emails) > 0
    error_message = "Indica al menos un correo para las alertas de presupuesto."
  }
}
