# -----------------------------------------------------------------------------
# Bootstrap de la cuenta (se aplica una sola vez, con estado local):
#   - Bucket S3 para el estado remoto de los entornos (versionado, KMS, sin acceso publico, solo TLS).
#   - Proveedor OIDC de GitHub y rol de despliegue para Actions (sin llaves estaticas).
#   - Presupuesto mensual con alertas por correo.
# -----------------------------------------------------------------------------

data "aws_caller_identity" "actual" {}
data "aws_partition" "actual" {}

locals {
  cuenta        = data.aws_caller_identity.actual.account_id
  bucket_estado = "${var.project}-tfstate-${local.cuenta}"
}

# --- Estado remoto -------------------------------------------------------------

resource "aws_kms_key" "estado" {
  description             = "Cifrado del estado de Terraform de ${var.project}"
  enable_key_rotation     = true
  deletion_window_in_days = 7
}

resource "aws_kms_alias" "estado" {
  name          = "alias/${var.project}-tfstate"
  target_key_id = aws_kms_key.estado.key_id
}

resource "aws_s3_bucket" "estado" {
  bucket = local.bucket_estado
}

resource "aws_s3_bucket_ownership_controls" "estado" {
  bucket = aws_s3_bucket.estado.id
  rule {
    object_ownership = "BucketOwnerEnforced"
  }
}

resource "aws_s3_bucket_public_access_block" "estado" {
  bucket                  = aws_s3_bucket.estado.id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_versioning" "estado" {
  bucket = aws_s3_bucket.estado.id
  versioning_configuration {
    status = "Enabled"
  }
}

resource "aws_s3_bucket_server_side_encryption_configuration" "estado" {
  bucket = aws_s3_bucket.estado.id
  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm     = "aws:kms"
      kms_master_key_id = aws_kms_key.estado.arn
    }
    bucket_key_enabled = true
  }
}

resource "aws_s3_bucket_lifecycle_configuration" "estado" {
  bucket = aws_s3_bucket.estado.id

  rule {
    id     = "versiones-antiguas"
    status = "Enabled"
    filter {}
    noncurrent_version_expiration {
      noncurrent_days = 90
    }
    abort_incomplete_multipart_upload {
      days_after_initiation = 1
    }
  }
}

# Solo TLS: cualquier acceso por HTTP se rechaza
data "aws_iam_policy_document" "estado" {
  statement {
    sid     = "SoloTLS"
    effect  = "Deny"
    actions = ["s3:*"]
    resources = [
      aws_s3_bucket.estado.arn,
      "${aws_s3_bucket.estado.arn}/*",
    ]
    principals {
      type        = "*"
      identifiers = ["*"]
    }
    condition {
      test     = "Bool"
      variable = "aws:SecureTransport"
      values   = ["false"]
    }
  }
}

resource "aws_s3_bucket_policy" "estado" {
  bucket = aws_s3_bucket.estado.id
  policy = data.aws_iam_policy_document.estado.json

  depends_on = [aws_s3_bucket_public_access_block.estado]
}

# --- GitHub Actions por OIDC ---------------------------------------------------

resource "aws_iam_openid_connect_provider" "github" {
  url            = "https://token.actions.githubusercontent.com"
  client_id_list = ["sts.amazonaws.com"]
}

# Solo el environment de GitHub indicado (con aprobacion manual) puede asumir el rol
data "aws_iam_policy_document" "confianza_github" {
  statement {
    effect  = "Allow"
    actions = ["sts:AssumeRoleWithWebIdentity"]
    principals {
      type        = "Federated"
      identifiers = [aws_iam_openid_connect_provider.github.arn]
    }
    condition {
      test     = "StringEquals"
      variable = "token.actions.githubusercontent.com:aud"
      values   = ["sts.amazonaws.com"]
    }
    condition {
      test     = "StringEquals"
      variable = "token.actions.githubusercontent.com:sub"
      values   = ["repo:${var.github_repository}:environment:${var.github_environment}"]
    }
  }
}

resource "aws_iam_role" "despliegue" {
  name                 = "${var.project}-github-deploy"
  description          = "Rol que GitHub Actions asume por OIDC para desplegar y destruir el entorno ${var.github_environment}"
  assume_role_policy   = data.aws_iam_policy_document.confianza_github.json
  max_session_duration = 3600
}

# El despliegue crea VPC, EKS, roles IAM, Aurora, MSK y KMS: necesita permisos amplios. Se acota quien puede
# asumir el rol (un environment protegido de un repositorio), no que puede hacer. En produccion: politica
# acotada por servicio y permissions boundary para los roles que crea.
resource "aws_iam_role_policy_attachment" "despliegue" {
  role       = aws_iam_role.despliegue.name
  policy_arn = "arn:${data.aws_partition.actual.partition}:iam::aws:policy/AdministratorAccess"
}

# --- Presupuesto ---------------------------------------------------------------

resource "aws_budgets_budget" "mensual" {
  name         = "${var.project}-mensual"
  budget_type  = "COST"
  limit_amount = tostring(var.monthly_budget_usd)
  limit_unit   = "USD"
  time_unit    = "MONTHLY"

  dynamic "notification" {
    for_each = toset([50, 80, 100])
    content {
      comparison_operator        = "GREATER_THAN"
      threshold                  = notification.value
      threshold_type             = "PERCENTAGE"
      notification_type          = "ACTUAL"
      subscriber_email_addresses = var.alert_emails
    }
  }

  notification {
    comparison_operator        = "GREATER_THAN"
    threshold                  = 100
    threshold_type             = "PERCENTAGE"
    notification_type          = "FORECASTED"
    subscriber_email_addresses = var.alert_emails
  }
}
