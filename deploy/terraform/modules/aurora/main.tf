# -----------------------------------------------------------------------------
# Aurora PostgreSQL Serverless v2: escala vertical por ACU sin reiniciar. Lector opcional para los reportes
# de cuenta-service (pool de lectura). Solo TLS, cifrado con KMS y contrasena maestra administrada por RDS
# en Secrets Manager (nunca pasa por Terraform).
# -----------------------------------------------------------------------------

data "aws_rds_engine_version" "postgres" {
  engine  = "aurora-postgresql"
  version = var.engine_major_version
  latest  = true
}

resource "aws_kms_key" "aurora" {
  description             = "Cifrado de Aurora ${var.name} (datos, Performance Insights y secreto maestro)"
  enable_key_rotation     = true
  deletion_window_in_days = 7
}

resource "aws_kms_alias" "aurora" {
  name          = "alias/${var.name}-aurora"
  target_key_id = aws_kms_key.aurora.key_id
}

resource "aws_security_group" "aurora" {
  name_prefix = "${var.name}-aurora-"
  description = "Aurora: solo PostgreSQL desde los nodos del cluster"
  vpc_id      = var.vpc_id

  lifecycle {
    create_before_destroy = true
  }
}

resource "aws_vpc_security_group_ingress_rule" "postgres" {
  # Claves estaticas: los ids de los security groups se conocen recien en el apply
  for_each = var.client_security_group_ids

  security_group_id            = aws_security_group.aurora.id
  description                  = "PostgreSQL desde ${each.key}"
  referenced_security_group_id = each.value
  ip_protocol                  = "tcp"
  from_port                    = 5432
  to_port                      = 5432
}

resource "aws_rds_cluster_parameter_group" "aurora" {
  name_prefix = "${var.name}-"
  family      = data.aws_rds_engine_version.postgres.parameter_group_family
  description = "Aurora ${var.name}: TLS obligatorio y registro de consultas lentas"

  parameter {
    name  = "rds.force_ssl"
    value = "1"
  }
  parameter {
    name  = "ssl_min_protocol_version"
    value = "TLSv1.2"
  }
  parameter {
    name  = "log_min_duration_statement"
    value = "500"
  }

  lifecycle {
    create_before_destroy = true
  }
}

resource "aws_cloudwatch_log_group" "postgres" {
  name              = "/aws/rds/cluster/${var.name}/postgresql"
  retention_in_days = var.log_retention_days
  kms_key_id        = var.logs_kms_key_arn
}

resource "aws_rds_cluster" "aurora" {
  cluster_identifier = var.name
  engine             = "aurora-postgresql"
  engine_mode        = "provisioned"
  engine_version     = data.aws_rds_engine_version.postgres.version_actual

  master_username                     = "banca_admin"
  manage_master_user_password         = true
  master_user_secret_kms_key_id       = aws_kms_key.aurora.key_id
  iam_database_authentication_enabled = true

  db_subnet_group_name            = var.db_subnet_group_name
  vpc_security_group_ids          = [aws_security_group.aurora.id]
  db_cluster_parameter_group_name = aws_rds_cluster_parameter_group.aurora.name

  storage_encrypted = true
  kms_key_id        = aws_kms_key.aurora.arn

  serverlessv2_scaling_configuration {
    min_capacity = var.min_acu
    max_capacity = var.max_acu
  }

  backup_retention_period         = 7
  preferred_backup_window         = "07:00-08:00"
  copy_tags_to_snapshot           = true
  enabled_cloudwatch_logs_exports = ["postgresql"]

  # Proteccion contra borrado accidental. Para destruir el entorno demo se desactiva primero
  # (terraform apply -var aurora_deletion_protection=false); no se toma snapshot final.
  deletion_protection = var.deletion_protection
  skip_final_snapshot = true
  apply_immediately   = true

  depends_on = [aws_cloudwatch_log_group.postgres]
}

resource "aws_rds_cluster_instance" "aurora" {
  count = 1 + var.reader_count

  identifier         = "${var.name}-${count.index}"
  cluster_identifier = aws_rds_cluster.aurora.id
  instance_class     = "db.serverless"
  engine             = aws_rds_cluster.aurora.engine
  engine_version     = aws_rds_cluster.aurora.engine_version

  db_subnet_group_name       = var.db_subnet_group_name
  publicly_accessible        = false
  auto_minor_version_upgrade = true

  performance_insights_enabled    = true
  performance_insights_kms_key_id = aws_kms_key.aurora.arn

  # La instancia 0 es la candidata preferida a escritor
  promotion_tier = count.index
}
