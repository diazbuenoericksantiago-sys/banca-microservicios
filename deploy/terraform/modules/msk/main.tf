# -----------------------------------------------------------------------------
# Amazon MSK provisionado: Kafka administrado con TLS cliente-broker y entre brokers, cifrado en reposo con
# KMS y autenticacion IAM (los pods se identifican con Pod Identity; no hay usuarios ni contrasenas de Kafka).
# -----------------------------------------------------------------------------

data "aws_msk_kafka_version" "kafka" {
  preferred_versions = var.kafka_versions
}

resource "aws_kms_key" "msk" {
  description             = "Cifrado en reposo de MSK ${var.name}"
  enable_key_rotation     = true
  deletion_window_in_days = 7
}

resource "aws_kms_alias" "msk" {
  name          = "alias/${var.name}-msk"
  target_key_id = aws_kms_key.msk.key_id
}

resource "aws_security_group" "msk" {
  name_prefix = "${var.name}-msk-"
  description = "MSK: solo el listener TLS + IAM desde los nodos del cluster"
  vpc_id      = var.vpc_id

  lifecycle {
    create_before_destroy = true
  }
}

resource "aws_vpc_security_group_ingress_rule" "iam_tls" {
  # Claves estaticas: los ids de los security groups se conocen recien en el apply
  for_each = var.client_security_group_ids

  security_group_id            = aws_security_group.msk.id
  description                  = "Kafka TLS + IAM desde ${each.key}"
  referenced_security_group_id = each.value
  ip_protocol                  = "tcp"
  from_port                    = 9098
  to_port                      = 9098
}

# Los topicos los crean los servicios (KafkaAdmin) con 3 particiones; no hay auto-creacion por uso.
resource "aws_msk_configuration" "kafka" {
  name           = "${var.name}-config"
  kafka_versions = [data.aws_msk_kafka_version.kafka.version]

  server_properties = <<-EOT
    auto.create.topics.enable=false
    default.replication.factor=${var.broker_count}
    min.insync.replicas=${var.broker_count - 1}
    num.partitions=3
    log.retention.hours=168
    unclean.leader.election.enable=false
  EOT

  lifecycle {
    create_before_destroy = true
  }
}

resource "aws_cloudwatch_log_group" "brokers" {
  name              = "/aws/msk/${var.name}"
  retention_in_days = var.log_retention_days
  kms_key_id        = var.logs_kms_key_arn
}

resource "aws_msk_cluster" "kafka" {
  cluster_name           = var.name
  kafka_version          = data.aws_msk_kafka_version.kafka.version
  number_of_broker_nodes = var.broker_count

  broker_node_group_info {
    instance_type   = var.instance_type
    client_subnets  = slice(var.subnet_ids, 0, var.broker_count)
    security_groups = [aws_security_group.msk.id]

    storage_info {
      ebs_storage_info {
        volume_size = var.volume_size_gb
      }
    }
  }

  client_authentication {
    unauthenticated = false
    sasl {
      iam = true
    }
  }

  encryption_info {
    encryption_at_rest_kms_key_arn = aws_kms_key.msk.arn
    encryption_in_transit {
      client_broker = "TLS"
      in_cluster    = true
    }
  }

  configuration_info {
    arn      = aws_msk_configuration.kafka.arn
    revision = aws_msk_configuration.kafka.latest_revision
  }

  logging_info {
    broker_logs {
      cloudwatch_logs {
        enabled   = true
        log_group = aws_cloudwatch_log_group.brokers.name
      }
    }
  }
}
