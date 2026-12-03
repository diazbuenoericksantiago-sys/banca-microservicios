# 0012. AWS con EKS, Aurora Serverless v2 y MSK, mediante Terraform

Estado: aceptada

## Contexto

Se pidió infraestructura como código en AWS o Azure, con escalado horizontal y vertical, usando créditos.

## Decisión

Terraform con módulos fijados por versión: VPC de 2 zonas con un solo NAT, **EKS Auto Mode**, Aurora PostgreSQL Serverless v2, MSK con TLS e IAM, ECR, y Secrets Manager con KMS. La aplicación se despliega con un chart Helm genérico, con HPA (CPU), VPA (memoria), PDB, Pod Identity y External Secrets. El ciclo es `apply` → demo → `destroy`, con alertas de presupuesto.

## Alternativas consideradas

ECS Fargate (más simple, pero sin VPA ni el ecosistema Kubernetes). Azure AKS (equivalente; se eligió AWS por los créditos disponibles).

## Consecuencias

Costo aproximado de USD 9–10 por día mientras está levantado; por eso se destruye después de la demo. El estado de Terraform vive en S3 con bloqueo nativo, y CI se autentica por OIDC, sin llaves estáticas.
