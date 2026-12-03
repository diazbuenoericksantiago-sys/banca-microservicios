# -----------------------------------------------------------------------------
# Repositorios de imagenes: etiquetas inmutables (cada despliegue usa el SHA del commit), escaneo al subir,
# cifrado con KMS y limpieza automatica.
# -----------------------------------------------------------------------------

resource "aws_kms_key" "ecr" {
  description             = "Cifrado de las imagenes de ${var.prefix}"
  enable_key_rotation     = true
  deletion_window_in_days = 7
}

resource "aws_kms_alias" "ecr" {
  name          = "alias/${replace(var.prefix, "/", "-")}-ecr"
  target_key_id = aws_kms_key.ecr.key_id
}

resource "aws_ecr_repository" "imagen" {
  for_each = toset(var.repositories)

  name                 = "${var.prefix}/${each.value}"
  image_tag_mutability = "IMMUTABLE"
  force_delete         = var.force_delete

  image_scanning_configuration {
    scan_on_push = true
  }

  encryption_configuration {
    encryption_type = "KMS"
    kms_key         = aws_kms_key.ecr.arn
  }
}

resource "aws_ecr_lifecycle_policy" "imagen" {
  for_each   = aws_ecr_repository.imagen
  repository = each.value.name

  policy = jsonencode({
    rules = [
      {
        rulePriority = 1
        description  = "Imagenes sin etiqueta: 1 dia"
        selection = {
          tagStatus   = "untagged"
          countType   = "sinceImagePushed"
          countUnit   = "days"
          countNumber = 1
        }
        action = { type = "expire" }
      },
      {
        rulePriority = 2
        description  = "Se conservan las ultimas ${var.images_to_keep} imagenes"
        selection = {
          tagStatus   = "any"
          countType   = "imageCountMoreThan"
          countNumber = var.images_to_keep
        }
        action = { type = "expire" }
      },
    ]
  })
}
