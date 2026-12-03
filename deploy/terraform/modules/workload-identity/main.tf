# -----------------------------------------------------------------------------
# Identidad de un workload con EKS Pod Identity: rol IAM con permisos minimos, asociado a una ServiceAccount.
# El pod obtiene credenciales temporales del agente del nodo; no hay llaves en el contenedor.
# -----------------------------------------------------------------------------

data "aws_iam_policy_document" "confianza" {
  statement {
    effect  = "Allow"
    actions = ["sts:AssumeRole", "sts:TagSession"]
    principals {
      type        = "Service"
      identifiers = ["pods.eks.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "workload" {
  name               = var.name
  description        = "Pod Identity de ${var.namespace}/${var.service_account}"
  assume_role_policy = data.aws_iam_policy_document.confianza.json
}

resource "aws_iam_role_policy" "permisos" {
  name   = "permisos"
  role   = aws_iam_role.workload.id
  policy = var.policy_json
}

resource "aws_eks_pod_identity_association" "workload" {
  cluster_name    = var.cluster_name
  namespace       = var.namespace
  service_account = var.service_account
  role_arn        = aws_iam_role.workload.arn
}
