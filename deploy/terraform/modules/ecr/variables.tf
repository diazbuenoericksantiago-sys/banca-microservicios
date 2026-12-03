variable "prefix" {
  description = "Prefijo de los repositorios (p. ej. banca)."
  type        = string
}

variable "repositories" {
  description = "Nombres de los repositorios."
  type        = list(string)
}

variable "images_to_keep" {
  description = "Imagenes etiquetadas que se conservan por repositorio."
  type        = number
  default     = 10
}

variable "force_delete" {
  description = "Permite destruir el repositorio aunque tenga imagenes (entorno efimero)."
  type        = bool
  default     = true
}
