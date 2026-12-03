# -----------------------------------------------------------------------------
# Plataforma sobre EKS Auto Mode (lo que Auto Mode no trae):
#   - metrics-server (metricas de CPU para el HPA) y VPA (recomendador + actualizador de memoria).
#   - External Secrets Operator con Pod Identity: Secrets Manager -> Secrets de Kubernetes.
#   - Chart banca-platform: namespace de la app, ClusterSecretStore, IngressClass del ALB, NodePool Graviton
#     (spot con respaldo on-demand), CA de RDS y el Job que crea bases y usuarios por servicio en Aurora.
#   - Certificado del ALB (ACM) y WAF opcional.
# -----------------------------------------------------------------------------

data "aws_region" "actual" {}

locals {
  region = data.aws_region.actual.region
}

# --- Componentes de terceros -----------------------------------------------------

resource "helm_release" "metrics_server" {
  name       = "metrics-server"
  repository = "https://kubernetes-sigs.github.io/metrics-server/"
  chart      = "metrics-server"
  version    = var.chart_versions.metrics_server
  namespace  = "kube-system"
  wait       = true
}

resource "helm_release" "vpa" {
  name             = "vpa"
  repository       = "https://charts.fairwinds.com/stable"
  chart            = "vpa"
  version          = var.chart_versions.vpa
  namespace        = "vpa"
  create_namespace = true
  wait             = true

  depends_on = [helm_release.metrics_server]
}

resource "helm_release" "external_secrets" {
  name             = "external-secrets"
  repository       = "https://charts.external-secrets.io"
  chart            = "external-secrets"
  version          = var.chart_versions.external_secrets
  namespace        = "external-secrets"
  create_namespace = true
  wait             = true

  values = [yamlencode({
    installCRDs    = true
    serviceAccount = { name = "external-secrets" }
  })]
}

# External Secrets solo lee los secretos de la aplicacion y el secreto maestro de Aurora
data "aws_iam_policy_document" "external_secrets" {
  statement {
    sid       = "LeerSecretos"
    actions   = ["secretsmanager:GetSecretValue", "secretsmanager:DescribeSecret"]
    resources = concat(var.secret_arns, [var.db_master_secret_arn])
  }
  statement {
    sid       = "Descifrar"
    actions   = ["kms:Decrypt"]
    resources = var.secret_kms_key_arns
    condition {
      test     = "StringEquals"
      variable = "kms:ViaService"
      values   = ["secretsmanager.${local.region}.amazonaws.com"]
    }
  }
}

module "external_secrets_identity" {
  source = "../workload-identity"

  name            = "${var.name}-external-secrets"
  cluster_name    = var.cluster_name
  namespace       = "external-secrets"
  service_account = "external-secrets"
  policy_json     = data.aws_iam_policy_document.external_secrets.json
}

# --- Certificado del ALB -----------------------------------------------------------
# Sin dominio propio se importa un certificado autofirmado (la llave queda en el estado cifrado con KMS).
# Con dominio, pasar certificate_arn de un certificado de ACM validado por DNS.

resource "tls_private_key" "alb" {
  count     = var.certificate_arn == null ? 1 : 0
  algorithm = "RSA"
  rsa_bits  = 2048
}

resource "tls_self_signed_cert" "alb" {
  count = var.certificate_arn == null ? 1 : 0

  private_key_pem       = tls_private_key.alb[0].private_key_pem
  validity_period_hours = 24 * 30
  allowed_uses          = ["key_encipherment", "digital_signature", "server_auth"]
  dns_names             = [var.self_signed_common_name]

  subject {
    common_name  = var.self_signed_common_name
    organization = "Banca Demo"
  }
}

resource "aws_acm_certificate" "alb" {
  count = var.certificate_arn == null ? 1 : 0

  private_key      = tls_private_key.alb[0].private_key_pem
  certificate_body = tls_self_signed_cert.alb[0].cert_pem

  lifecycle {
    create_before_destroy = true
  }
}

locals {
  certificate_arn = coalesce(var.certificate_arn, try(aws_acm_certificate.alb[0].arn, null))
}

# --- WAF opcional delante del ALB ---------------------------------------------------

resource "aws_wafv2_web_acl" "alb" {
  count = var.enable_waf ? 1 : 0

  name        = "${var.name}-alb"
  description = "Reglas administradas de AWS y limite por IP delante del ALB"
  scope       = "REGIONAL"

  default_action {
    allow {}
  }

  dynamic "rule" {
    for_each = {
      AWSManagedRulesAmazonIpReputationList = 1
      AWSManagedRulesCommonRuleSet          = 2
      AWSManagedRulesKnownBadInputsRuleSet  = 3
      AWSManagedRulesSQLiRuleSet            = 4
    }
    content {
      name     = rule.key
      priority = rule.value
      override_action {
        none {}
      }
      statement {
        managed_rule_group_statement {
          vendor_name = "AWS"
          name        = rule.key
        }
      }
      visibility_config {
        cloudwatch_metrics_enabled = true
        metric_name                = rule.key
        sampled_requests_enabled   = true
      }
    }
  }

  rule {
    name     = "LimitePorIp"
    priority = 10
    action {
      block {}
    }
    statement {
      rate_based_statement {
        limit              = var.waf_rate_limit_per_5min
        aggregate_key_type = "IP"
      }
    }
    visibility_config {
      cloudwatch_metrics_enabled = true
      metric_name                = "LimitePorIp"
      sampled_requests_enabled   = true
    }
  }

  visibility_config {
    cloudwatch_metrics_enabled = true
    metric_name                = "${var.name}-alb"
    sampled_requests_enabled   = true
  }
}

resource "aws_cloudwatch_log_group" "waf" {
  count = var.enable_waf ? 1 : 0

  # WAF exige el prefijo aws-waf-logs-
  name              = "aws-waf-logs-${var.name}"
  retention_in_days = var.log_retention_days
  kms_key_id        = var.logs_kms_key_arn
}

resource "aws_wafv2_web_acl_logging_configuration" "alb" {
  count = var.enable_waf ? 1 : 0

  resource_arn            = aws_wafv2_web_acl.alb[0].arn
  log_destination_configs = [aws_cloudwatch_log_group.waf[0].arn]
}

# --- Namespace y chart de plataforma propio ------------------------------------------

resource "kubernetes_namespace_v1" "app" {
  metadata {
    name = var.namespace
    labels = {
      # Pod Security Standards: solo pods "restricted" (sin root, sin privilegios, seccomp)
      "pod-security.kubernetes.io/enforce" = "restricted"
      "pod-security.kubernetes.io/audit"   = "restricted"
      "pod-security.kubernetes.io/warn"    = "restricted"
    }
  }
}

# Cadena de certificados de RDS para sslmode=verify-full
data "http" "rds_ca" {
  url = "https://truststore.pki.rds.amazonaws.com/${local.region}/${local.region}-bundle.pem"

  lifecycle {
    postcondition {
      condition     = self.status_code == 200 && strcontains(self.response_body, "BEGIN CERTIFICATE")
      error_message = "No se pudo descargar la CA de RDS."
    }
  }
}

resource "helm_release" "banca_platform" {
  name      = "banca-platform"
  chart     = "${path.module}/../../../helm/banca-platform"
  namespace = kubernetes_namespace_v1.app.metadata[0].name
  wait      = true
  timeout   = 900

  values = [yamlencode({
    region = local.region
    secretStore = {
      name = var.secret_store_name
    }
    rdsCa = data.http.rds_ca.response_body
    database = {
      host                = var.db_writer_endpoint
      port                = var.db_port
      masterSecretArn     = var.db_master_secret_arn
      services            = var.db_services
      bootstrapImage      = var.db_bootstrap_image
      secretRefreshPeriod = "1h"
    }
    ingressClass = {
      name           = var.ingress_class_name
      group          = var.name
      certificateArn = local.certificate_arn
      inboundCidrs   = var.alb_inbound_cidrs
      sslPolicy      = "ELBSecurityPolicy-TLS13-1-2-2021-06"
    }
    nodePool = var.node_pool
  })]

  depends_on = [
    helm_release.external_secrets,
    module.external_secrets_identity,
  ]
}
