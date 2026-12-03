# -----------------------------------------------------------------------------
# Secretos de la aplicacion en Secrets Manager, cifrados con KMS. Se generan con recursos efimeros y se
# escriben con argumentos write-only: las llaves y contrasenas NO quedan en el estado de Terraform.
# External Secrets los sincroniza hacia Kubernetes. Para rotarlos, incrementar var.secret_version.
# -----------------------------------------------------------------------------

resource "aws_kms_key" "secretos" {
  description             = "Cifrado de los secretos de ${var.prefix}"
  enable_key_rotation     = true
  deletion_window_in_days = 7
}

resource "aws_kms_alias" "secretos" {
  name          = "alias/${replace(var.prefix, "/", "-")}-secrets"
  target_key_id = aws_kms_key.secretos.key_id
}

# --- Material generado (efimero: no se persiste) ---------------------------------

ephemeral "tls_private_key" "jwt" {
  algorithm = "RSA"
  rsa_bits  = 2048
}

ephemeral "tls_private_key" "jwe" {
  algorithm = "RSA"
  rsa_bits  = 2048
}

ephemeral "random_password" "clave" {
  for_each = toset(["cliente-owner", "cliente-app", "cuenta-owner", "cuenta-app", "admin"])

  length  = 32
  special = false
}

locals {
  descripciones = {
    jwt          = "Par RSA con el que cliente-service firma los JWT (RS256)"
    jwe          = "Par RSA para el cifrado opcional de cuerpos (JWE RSA-OAEP-256)"
    "db/cliente" = "Usuarios de clientes_db: owner (Flyway, DDL) y app (DML)"
    "db/cuenta"  = "Usuarios de cuentas_db: owner (Flyway, DDL) y app (DML)"
    admin        = "Operador ADMIN inicial de cliente-service"
  }

  # Valores efimeros: solo pueden ir a argumentos write-only
  valores = {
    jwt = {
      private_key = ephemeral.tls_private_key.jwt.private_key_pem_pkcs8
      public_key  = ephemeral.tls_private_key.jwt.public_key_pem
    }
    jwe = {
      private_key = ephemeral.tls_private_key.jwe.private_key_pem_pkcs8
      public_key  = ephemeral.tls_private_key.jwe.public_key_pem
    }
    "db/cliente" = {
      owner_password = ephemeral.random_password.clave["cliente-owner"].result
      app_password   = ephemeral.random_password.clave["cliente-app"].result
    }
    "db/cuenta" = {
      owner_password = ephemeral.random_password.clave["cuenta-owner"].result
      app_password   = ephemeral.random_password.clave["cuenta-app"].result
    }
    admin = {
      username = "admin"
      password = ephemeral.random_password.clave["admin"].result
    }
  }
}

resource "aws_secretsmanager_secret" "secreto" {
  for_each = local.descripciones

  name        = "${var.prefix}/${each.key}"
  description = each.value
  kms_key_id  = aws_kms_key.secretos.arn

  # Entorno efimero: permite recrear el mismo nombre justo despues de un destroy
  recovery_window_in_days = 0
}

resource "aws_secretsmanager_secret_version" "secreto" {
  for_each = aws_secretsmanager_secret.secreto

  secret_id                = each.value.id
  secret_string_wo         = jsonencode(local.valores[each.key])
  secret_string_wo_version = var.secret_version
}
