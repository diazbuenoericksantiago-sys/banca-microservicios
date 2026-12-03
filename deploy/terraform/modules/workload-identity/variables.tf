variable "name" {
  description = "Nombre del rol IAM."
  type        = string
}

variable "cluster_name" {
  description = "Cluster EKS."
  type        = string
}

variable "namespace" {
  description = "Namespace de la ServiceAccount."
  type        = string
}

variable "service_account" {
  description = "Nombre de la ServiceAccount."
  type        = string
}

variable "policy_json" {
  description = "Politica IAM (JSON) con los permisos del workload."
  type        = string
}
