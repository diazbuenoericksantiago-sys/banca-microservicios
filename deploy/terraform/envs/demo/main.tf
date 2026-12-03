# -----------------------------------------------------------------------------
# Entorno demo: se levanta para la demostracion y se destruye despues (ver docs/despliegue-aws.md).
# Los microservicios NO se despliegan aqui: los instala el pipeline con Helm usando la salida helm_values.
# -----------------------------------------------------------------------------

data "aws_caller_identity" "actual" {}
data "aws_partition" "actual" {}
data "aws_availability_zones" "disponibles" {
  state = "available"
}

locals {
  name      = "${var.project}-${var.environment}"
  account   = data.aws_caller_identity.actual.account_id
  partition = data.aws_partition.actual.partition
  azs       = slice(data.aws_availability_zones.disponibles.names, 0, 2)

  servicios = {
    "cliente-service" = { base = "clientes_db", usuario = "cliente" }
    "cuenta-service"  = { base = "cuentas_db", usuario = "cuenta" }
  }
}

# --- Llave KMS para todos los grupos de logs (VPC, EKS, Aurora, MSK, WAF) ------------

data "aws_iam_policy_document" "logs_kms" {
  statement {
    sid       = "AdministracionDeLaCuenta"
    actions   = ["kms:*"]
    resources = ["*"]
    principals {
      type        = "AWS"
      identifiers = ["arn:${local.partition}:iam::${local.account}:root"]
    }
  }
  statement {
    sid = "CloudWatchLogs"
    actions = [
      "kms:Encrypt",
      "kms:Decrypt",
      "kms:ReEncrypt*",
      "kms:GenerateDataKey*",
      "kms:DescribeKey",
    ]
    resources = ["*"]
    principals {
      type        = "Service"
      identifiers = ["logs.${var.region}.amazonaws.com"]
    }
    condition {
      test     = "ArnLike"
      variable = "kms:EncryptionContext:aws:logs:arn"
      values   = ["arn:${local.partition}:logs:${var.region}:${local.account}:log-group:*"]
    }
  }
}

resource "aws_kms_key" "logs" {
  description             = "Cifrado de los logs de ${local.name}"
  enable_key_rotation     = true
  deletion_window_in_days = 7
  policy                  = data.aws_iam_policy_document.logs_kms.json
}

resource "aws_kms_alias" "logs" {
  name          = "alias/${local.name}-logs"
  target_key_id = aws_kms_key.logs.key_id
}

# --- Infraestructura -----------------------------------------------------------------

module "network" {
  source = "../../modules/network"

  name               = local.name
  cidr               = var.vpc_cidr
  azs                = local.azs
  log_retention_days = var.log_retention_days
  logs_kms_key_arn   = aws_kms_key.logs.arn
}

module "eks" {
  source = "../../modules/eks"

  name                = local.name
  kubernetes_version  = var.kubernetes_version
  vpc_id              = module.network.vpc_id
  subnet_ids          = module.network.private_subnet_ids
  public_access_cidrs = var.api_public_cidrs
  admin_role_arns     = var.cluster_admin_role_arns
  log_retention_days  = var.log_retention_days
  logs_kms_key_arn    = aws_kms_key.logs.arn
}

module "ecr" {
  source = "../../modules/ecr"

  prefix       = var.project
  repositories = keys(local.servicios)
}

module "secrets" {
  source = "../../modules/secrets"

  prefix = "${var.project}/${var.environment}"
}

module "aurora" {
  source = "../../modules/aurora"

  name                      = local.name
  vpc_id                    = module.network.vpc_id
  db_subnet_group_name      = module.network.database_subnet_group_name
  client_security_group_ids = { eks = module.eks.cluster_security_group_id }
  min_acu                   = var.aurora_min_acu
  max_acu                   = var.aurora_max_acu
  reader_count              = var.aurora_reader_count
  deletion_protection       = var.aurora_deletion_protection
  log_retention_days        = var.log_retention_days
  logs_kms_key_arn          = aws_kms_key.logs.arn
}

module "msk" {
  source = "../../modules/msk"

  name                      = local.name
  vpc_id                    = module.network.vpc_id
  subnet_ids                = module.network.private_subnet_ids
  client_security_group_ids = { eks = module.eks.cluster_security_group_id }
  instance_type             = var.msk_instance_type
  log_retention_days        = var.log_retention_days
  logs_kms_key_arn          = aws_kms_key.logs.arn
}

module "platform" {
  source = "../../modules/platform"

  name                 = local.name
  cluster_name         = module.eks.cluster_name
  namespace            = var.namespace
  secret_arns          = module.secrets.arns
  secret_kms_key_arns  = [module.secrets.kms_key_arn, module.aurora.kms_key_arn]
  db_master_secret_arn = module.aurora.master_user_secret_arn
  db_writer_endpoint   = module.aurora.writer_endpoint
  db_port              = module.aurora.port
  db_services = [
    for nombre, svc in local.servicios : {
      name     = svc.usuario
      database = svc.base
      secret   = module.secrets.names["db/${svc.usuario}"]
    }
  ]
  alb_inbound_cidrs  = var.alb_inbound_cidrs
  certificate_arn    = var.certificate_arn
  enable_waf         = var.enable_waf
  log_retention_days = var.log_retention_days
  logs_kms_key_arn   = aws_kms_key.logs.arn
}

# --- Identidad de los microservicios ante MSK (IAM, minimo privilegio) ------------------

locals {
  topico          = "clientes.v1.eventos"
  msk_recurso     = "arn:${local.partition}:kafka:${var.region}:${local.account}"
  msk_sufijo      = "${module.msk.cluster_name}/${module.msk.cluster_uuid}"
  arn_topico      = "${local.msk_recurso}:topic/${local.msk_sufijo}/${local.topico}"
  arn_topico_dlt  = "${local.msk_recurso}:topic/${local.msk_sufijo}/${local.topico}.DLT"
  arn_grupo       = "${local.msk_recurso}:group/${local.msk_sufijo}/cuenta-service"
  acciones_enlace = ["kafka-cluster:Connect", "kafka-cluster:DescribeCluster", "kafka-cluster:WriteDataIdempotently"]
  acciones_crear  = ["kafka-cluster:CreateTopic", "kafka-cluster:DescribeTopic", "kafka-cluster:DescribeTopicDynamicConfiguration"]
}

# cliente-service: publica eventos (outbox) y crea su topico
data "aws_iam_policy_document" "cliente_msk" {
  statement {
    sid       = "Conexion"
    actions   = local.acciones_enlace
    resources = [module.msk.cluster_arn]
  }
  statement {
    sid       = "PublicarEventos"
    actions   = concat(local.acciones_crear, ["kafka-cluster:WriteData"])
    resources = [local.arn_topico]
  }
}

# cuenta-service: consume eventos con su grupo y publica los venenosos en la DLT
data "aws_iam_policy_document" "cuenta_msk" {
  statement {
    sid       = "Conexion"
    actions   = local.acciones_enlace
    resources = [module.msk.cluster_arn]
  }
  statement {
    sid       = "ConsumirEventos"
    actions   = ["kafka-cluster:DescribeTopic", "kafka-cluster:ReadData"]
    resources = [local.arn_topico]
  }
  statement {
    sid       = "GrupoDeConsumo"
    actions   = ["kafka-cluster:DescribeGroup", "kafka-cluster:AlterGroup"]
    resources = [local.arn_grupo]
  }
  statement {
    sid       = "PublicarDlt"
    actions   = concat(local.acciones_crear, ["kafka-cluster:WriteData"])
    resources = [local.arn_topico_dlt]
  }
}

module "identidad" {
  source   = "../../modules/workload-identity"
  for_each = local.servicios

  name            = "${local.name}-${each.key}"
  cluster_name    = module.eks.cluster_name
  namespace       = module.platform.namespace
  service_account = each.key
  policy_json     = each.key == "cliente-service" ? data.aws_iam_policy_document.cliente_msk.json : data.aws_iam_policy_document.cuenta_msk.json
}

# --- Valores de Helm por servicio (los consume el pipeline de despliegue) ----------------

locals {
  jdbc = { for nombre, svc in local.servicios : nombre => {
    escritor = "jdbc:postgresql://${module.aurora.writer_endpoint}:${module.aurora.port}/${svc.base}?sslmode=verify-full&sslrootcert=/run/secrets/ca.crt"
    lector   = "jdbc:postgresql://${module.aurora.reader_endpoint}:${module.aurora.port}/${svc.base}?sslmode=verify-full&sslrootcert=/run/secrets/ca.crt"
  } }

  helm_values = { for nombre, svc in local.servicios : nombre => {
    image = {
      repository = module.ecr.repository_urls[nombre]
    }
    ingress = {
      className = module.platform.ingress_class_name
      wafAclArn = module.platform.waf_acl_arn
    }
    externalSecret = {
      store  = module.platform.secret_store_name
      prefix = "${var.project}/${var.environment}"
    }
    networkPolicy = {
      albCidrs  = module.network.public_subnet_cidrs
      nodeCidrs = module.network.private_subnet_cidrs
    }
    env = merge(
      {
        KAFKA_BOOTSTRAP_SERVERS = module.msk.bootstrap_brokers_iam
        KAFKA_REPLICAS          = tostring(module.msk.replication_factor)
        DB_URL                  = local.jdbc[nombre].escritor
        SPRING_FLYWAY_URL       = local.jdbc[nombre].escritor
      },
      nombre == "cuenta-service" ? { DB_READER_URL = local.jdbc[nombre].lector } : {},
    )
  } }
}
