variable "prefix" {
  description = "Prefijo de los secretos (p. ej. banca/demo)."
  type        = string
}

variable "secret_version" {
  description = "Version de los secretos write-only. Incrementarla regenera y reescribe todos (rotacion)."
  type        = number
  default     = 1
}
