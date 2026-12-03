# Despliegue en AWS

El entorno `demo` se levanta para la demostración y se destruye al terminar. Todo está en
[`deploy/terraform`](../deploy/terraform) (infraestructura) y [`deploy/helm`](../deploy/helm) (aplicación).

> **Estado de esta entrega:** la IaC está validada (ver [Validación local de la IaC](#validación-local-de-la-iac); en
> CI corre en cada push), pero no se aplicó en una cuenta real para no incurrir en costos. Esta guía es el
> procedimiento para hacerlo.

## Arquitectura

```mermaid
flowchart LR
    U[Cliente HTTPS] --> WAF{{WAF opcional}} --> ALB[ALB<br/>TLS 1.2/1.3 · ACM]
    subgraph VPC["VPC 10.40.0.0/16 · 2 zonas"]
        subgraph PUB[Subredes públicas]
            ALB
            NAT[NAT Gateway]
        end
        subgraph PRIV[Subredes privadas]
            subgraph EKS["EKS Auto Mode · namespace banca"]
                C[cliente-service<br/>HPA 2–6 · VPA]
                A[cuenta-service<br/>HPA 2–6 · VPA]
                ESO[External Secrets]
            end
            MSK{{MSK<br/>TLS + IAM}}
        end
        subgraph DB[Subredes de base de datos · sin salida]
            AU[(Aurora PostgreSQL<br/>Serverless v2)]
        end
    end
    ALB -- "/api/clientes, /api/auth, /api/seguridad" --> C
    ALB -- "/api/cuentas, /api/movimientos, /api/reportes" --> A
    C -- outbox --> MSK -- eventos --> A
    C & A -- "TLS verify-full" --> AU
    ESO -- Pod Identity --> SM[Secrets Manager + KMS]
```

| Componente | Recurso | Escalado |
|---|---|---|
| Red | VPC de 2 zonas: subredes públicas (ALB, NAT), privadas (nodos, pods, MSK) y de base de datos (sin ruta a internet). Un NAT (costo); flow logs cifrados. | — |
| Cómputo | **EKS Auto Mode**: AWS administra Karpenter, el controlador del ALB, Pod Identity, EBS y DNS. NodePool `graviton` (arm64, spot con respaldo on-demand, peso 50). | Horizontal de nodos: Karpenter crea y consolida nodos según los pods pendientes. |
| Servicios | Chart `banca-service`: Deployment, Service, Ingress, HPA, VPA, PDB, ExternalSecret, NetworkPolicy. | HPA por CPU (2–6 réplicas, estabilización de 5 min al bajar). VPA solo de memoria (`Recreate`). |
| Base de datos | **Aurora PostgreSQL Serverless v2**, una base y dos usuarios por servicio (igual que en local), `rds.force_ssl=1`, KMS, Performance Insights. | Vertical por ACU (0,5–4) sin reinicio; lector opcional (`aurora_reader_count`) para el pool de lectura de cuenta-service. |
| Mensajería | **MSK provisionado**, 2 brokers, TLS cliente-broker y entre brokers, KMS, autenticación IAM. | Vertical: tipo de instancia (`msk_instance_type`); horizontal: brokers y particiones. |
| Imágenes | **ECR** con etiquetas inmutables (SHA del commit), escaneo al subir, KMS y limpieza. | — |
| Secretos | **Secrets Manager + KMS**, sincronizados con **External Secrets** (Pod Identity). | — |
| Borde | ALB compartido (IngressClassParams con grupo), solo HTTPS, política TLS 1.3/1.2, encabezados inválidos descartados. WAF opcional (`enable_waf`). | Administrado por AWS. |

### Estructura

```
deploy/
├─ terraform/
│  ├─ bootstrap/        estado remoto (S3 + KMS), OIDC de GitHub + rol de despliegue, presupuesto
│  ├─ modules/          network, eks, aurora, msk, ecr, secrets, workload-identity, platform
│  └─ envs/demo/        composición del entorno; salida helm_values para el pipeline
└─ helm/
   ├─ banca-platform/   lo instala Terraform: ClusterSecretStore, IngressClass, NodePool, CA de RDS, Job de bases
   └─ banca-service/    chart genérico + values-cliente.yaml / values-cuenta.yaml
```

Terraform crea la infraestructura y la plataforma; los microservicios los instala Helm (pipeline o a mano) con
los valores que Terraform publica en la salida `helm_values` (endpoints de Aurora y MSK, repositorio de ECR, WAF,
CIDR). Así una nueva versión de la aplicación no requiere un `terraform apply`.

## Costo estimado

Precios de lista en `us-east-1`, entorno en reposo. Son aproximados: confirmar con la
[calculadora de AWS](https://calculator.aws/) antes de levantarlo.

| Recurso | USD/día aprox. |
|---|---|
| Plano de control de EKS | 2,40 |
| MSK (2 × `kafka.t3.small` + almacenamiento) | 2,30 |
| Nodos Graviton spot (2–3) + cargo de Auto Mode | 1,50–2,00 |
| Aurora Serverless v2 (0,5 ACU mínimo + almacenamiento) | 1,50 |
| NAT Gateway | 1,10 |
| ALB | 0,60 |
| IPv4 públicas, KMS, Secrets Manager, CloudWatch | 0,60 |
| **Total** | **≈ 9–10** |

El presupuesto de `bootstrap` avisa por correo al 50, 80 y 100 % del monto mensual (y al 100 % del pronóstico).
**Al terminar la demo, destruir el entorno** (sección [Destruir](#6-destruir)).

## Requisitos

- Cuenta de AWS con acceso por **IAM Identity Center** (`aws configure sso`): sin llaves de acceso estáticas.
- AWS CLI v2, Terraform ≥ 1.11, Helm ≥ 3.18, kubectl y Docker con `buildx`.
- Los proveedores `helm` y `kubernetes` de Terraform se autentican con `aws eks get-token`: el AWS CLI debe estar en
  el `PATH` de quien ejecuta `terraform apply`.

## 1. Bootstrap (una vez por cuenta)

Crea el bucket del estado remoto, el proveedor OIDC de GitHub con el rol de despliegue y el presupuesto. Usa estado
local (`terraform.tfstate`, ignorado por git).

```bash
cd deploy/terraform/bootstrap
cp terraform.tfvars.example terraform.tfvars     # correo para las alertas de presupuesto
terraform init
terraform apply
terraform output -raw backend_config > ../envs/demo/backend.hcl
terraform output github_deploy_role_arn           # para el environment "demo" de GitHub
```

## 2. Infraestructura del entorno demo

```bash
cd deploy/terraform/envs/demo
cp terraform.tfvars.example terraform.tfvars     # api_public_cidrs: tu IP publica con /32
terraform init -backend-config=backend.hcl
terraform plan -out demo.tfplan
terraform apply demo.tfplan                       # ~25-30 min (EKS, MSK y Aurora)
aws eks update-kubeconfig --name "$(terraform output -raw cluster_name)"
```

`apply` termina cuando la plataforma está lista: External Secrets sincronizó los secretos y el Job `db-bootstrap`
creó `clientes_db` y `cuentas_db` con sus usuarios `*_owner` y `*_app`.

```bash
kubectl -n banca get externalsecret,job
kubectl -n banca logs job/db-bootstrap            # solo si fallo (si termina bien, Helm lo borra)
```

## 3. Imágenes

El mismo Dockerfile del entorno local, construido para arm64 (Graviton) y amd64:

```bash
REGISTRO=$(terraform output -json ecr_repositories | jq -r '."cliente-service"' | cut -d/ -f1)
aws ecr get-login-password | docker login --username AWS --password-stdin "$REGISTRO"
ETIQUETA=$(git rev-parse HEAD)
for svc in cliente cuenta; do
  docker buildx build --platform linux/arm64,linux/amd64 -f deploy/docker/Dockerfile \
    --build-arg SERVICIO=$svc -t "$REGISTRO/banca/$svc-service:$ETIQUETA" --push .
done
```

## 4. Microservicios

```bash
cd deploy/terraform/envs/demo
for svc in cliente cuenta; do
  terraform output -json helm_values | jq -r ".\"$svc-service\"" > /tmp/$svc-entorno.yaml
  helm upgrade --install $svc-service ../../../helm/banca-service -n banca \
    -f ../../../helm/banca-service/values-$svc.yaml -f /tmp/$svc-entorno.yaml \
    --set image.tag="$ETIQUETA" --wait --timeout 10m
done
kubectl -n banca get ingress cliente-service -o jsonpath='{.status.loadBalancer.ingress[0].hostname}'
```

Ambos Ingress comparten un ALB. Al primer arranque, cliente-service crea el operador `admin` y el tópico
`clientes.v1.eventos`; cuenta-service crea la DLT. Flyway migra con el usuario `*_owner` y la aplicación opera con
`*_app` (solo DML).

## 5. Pruebas

Contraseña del operador:

```bash
aws secretsmanager get-secret-value --secret-id "$(terraform output -raw admin_secret_name)" \
  --query SecretString --output text | jq -r .password
```

**Postman:** entorno [`aws`](../postman/aws.postman_environment.json); `servidor` = DNS del ALB y `adminContrasena` =
la contraseña anterior. Con el certificado autofirmado hay que desactivar *SSL certificate verification* (Postman)
o usar `--insecure` (Newman):

```bash
npx newman@6.2.3 run postman/banca-microservicios.postman_collection.json \
  -e postman/aws.postman_environment.json --env-var servidor=<dns-del-alb> \
  --env-var adminContrasena=<contrasena> --insecure
```

**Carga y escalado:** mientras corre k6, observar cómo el HPA agrega réplicas y Karpenter agrega nodos.

```bash
# --insecure-skip-tls-verify solo con el certificado autofirmado
BASE_URL=https://<dns-del-alb>/api ADMIN_CONTRASENA=<contrasena> RPS=150 DURACION=5m   bash scripts/perf/k6.sh --insecure-skip-tls-verify
kubectl -n banca get hpa -w
kubectl get nodes -L karpenter.sh/capacity-type,kubernetes.io/arch -w
kubectl -n banca describe vpa cuenta-service       # recomendacion de memoria
```

**Documentación:** `https://<dns-del-alb>/docs/clientes/swagger-ui.html` y `/docs/cuentas/swagger-ui.html`.

## 6. Destruir

El orden importa. El ALB lo crea Kubernetes, no Terraform: si no se borra antes, la VPC no se puede eliminar.

```bash
# --wait espera a que se borren los Ingress, y su finalizador no se libera hasta que se elimina el ALB
helm uninstall cliente-service cuenta-service -n banca --wait --timeout 10m
kubectl -n banca get ingress                     # debe responder "No resources found"

cd deploy/terraform/envs/demo
# Aurora tiene proteccion contra borrado: se desactiva de forma explicita antes de destruir
terraform apply -target=module.aurora -var aurora_deletion_protection=false
terraform destroy
```

`bootstrap` se conserva: el estado, el rol de OIDC y el presupuesto no tienen costo relevante.

## CI/CD

GitHub Actions despliega y destruye con los mismos pasos (`deploy.yml` y `destroy.yml`, manuales):

- Se autentica por **OIDC** con el rol `banca-github-deploy`. Solo lo puede asumir el environment `demo` del
  repositorio, que exige aprobación manual.
- Construye las imágenes multi-arquitectura, las sube a ECR con el SHA del commit, aplica Terraform e instala los
  charts con Helm.
- Los runners alojados de GitHub no tienen IP fija: el workflow agrega su IP pública (`/32`) a `api_public_cidrs`
  junto con la del operador y la retira en la siguiente ejecución.

## Seguridad del despliegue

| Control | Implementación |
|---|---|
| Identidad sin llaves | Operador por IAM Identity Center; CI por OIDC; pods por **EKS Pod Identity** (MSK y External Secrets). |
| Mínimo privilegio | cliente-service solo escribe en su tópico; cuenta-service solo lee ese tópico, usa su grupo y escribe en la DLT. External Secrets solo lee los secretos de la aplicación y el maestro de Aurora. |
| Secretos | Generados con recursos **efímeros** de Terraform y escritos con argumentos *write-only*: las llaves JWT/JWE y las contraseñas **no quedan en el estado**. La contraseña maestra de Aurora la administra RDS. Se montan como archivos (configtree), no como variables de entorno. |
| Cifrado en reposo | KMS con rotación: Aurora, MSK, ECR, Secrets Manager, secretos de Kubernetes (etcd), logs y estado de Terraform. |
| Cifrado en tránsito | ALB solo HTTPS (TLS 1.3/1.2); Aurora `verify-full` con la CA de RDS; MSK TLS + IAM. |
| Red | Aurora en subredes sin salida y solo desde el security group del cluster; MSK igual, en el puerto 9098. NetworkPolicy: los pods solo aceptan el puerto HTTP desde el ALB y los nodos. Actuator no se expone por el ALB. |
| Pods | Pod Security Standards `restricted` en el namespace: sin root, sin escalamiento de privilegios, sin capabilities, raíz de solo lectura, seccomp. |
| Auditoría | Logs del plano de control de EKS (api, audit, authenticator, controllerManager, scheduler), flow logs de la VPC, logs de Aurora, MSK y WAF. |

## Excepciones documentadas

Los escáneres (Trivy, Snyk IaC y Gitleaks) corren con umbral de severidad media. Estas son las únicas excepciones,
cada una explícita en el código:

| Hallazgo | Decisión |
|---|---|
| Trivy AVD-AWS-0040: endpoint público de EKS | Necesario para que el operador y GitHub Actions lleguen a la API sin VPN ni runner propio. Se restringe por CIDR (`api_public_cidrs`, sin valor por defecto) y toda llamada se autentica con IAM. En producción: endpoint privado y runners dentro de la VPC. |
| Trivy KSV-0109 en el ConfigMap `db-bootstrap` | Falso positivo: el script contiene la sentencia `ALTER ROLE ... PASSWORD`, pero las contraseñas llegan desde un Secret por variables de entorno (`\getenv`). |
| Gitleaks `generic-api-key` en `modules/secrets` | Falso positivo: `private_key = ephemeral.tls_private_key.jwt.private_key_pem_pkcs8` es una referencia a un valor efímero que Terraform genera y escribe en Secrets Manager sin guardarlo en el estado. `.gitleaks.toml` admite solo referencias completas de Terraform (`ephemeral.`, `var.`, `local.`, `data.`, `module.`) en archivos `.tf` y en la documentación `.md`, que la cita; un valor literal en esos archivos, o la referencia en cualquier otro tipo de archivo, se sigue detectando. |

Otras decisiones conscientes, sin hallazgo de severidad media o superior:

- El rol de despliegue de CI tiene `AdministratorAccess` porque crea IAM, VPC, EKS, RDS y MSK. Se limita *quién*
  puede asumirlo (un environment protegido de un repositorio, sesiones de 1 hora). En producción: política acotada
  por servicio y *permissions boundary* para los roles que crea.
- Sin dominio propio, el ALB usa un certificado autofirmado importado en ACM; su llave privada queda en el estado
  de Terraform (cifrado con KMS en S3). Con dominio, se pasa `certificate_arn` de un certificado de ACM validado
  por DNS y no hay llave en el estado.
- Snyk IaC reporta dos hallazgos de severidad baja en el bucket del estado: *MFA delete* (solo se puede activar con
  la cuenta root) y registro de accesos (requiere otro bucket). El bucket está versionado, cifrado, sin acceso
  público y solo acepta TLS.

## Validación local de la IaC

Sin instalar nada (todo en contenedores) y sin credenciales de AWS:

```bash
sh scripts/iac/validate.sh
```

| Paso | Herramienta |
|---|---|
| Formato y validación | `terraform fmt -check` y `terraform validate` (bootstrap y demo) |
| Lint | `tflint` con el ruleset de AWS |
| Charts | `helm lint --strict` y render con los valores de ejemplo de `deploy/helm/*/ci` |
| Esquemas | `kubeconform` contra Kubernetes 1.36 y los CRD (External Secrets, VPA, Karpenter, EKS) |
| Seguridad | `trivy config` sobre Terraform (incluidos los módulos de terceros) y los manifiestos renderizados |

El gate de pre-commit lo ejecuta cuando cambia algo en `deploy/` y además corre `snyk iac test`.

## Solución de problemas

| Síntoma | Revisar |
|---|---|
| Pods en `Pending` | `kubectl get nodeclaims` y eventos del pod: límites del NodePool o falta de capacidad spot (cae a on-demand). |
| Pods en `CreateContainerConfigError` | `kubectl -n banca get externalsecret`: el secreto no se sincronizó (permisos de Pod Identity de External Secrets). |
| cuenta-service responde `CLIENTE_NO_DISPONIBLE` | Consistencia eventual: el evento del cliente aún no llegó. Ver logs de cliente-service (outbox) y permisos IAM de MSK. |
| El ALB no aparece | `kubectl -n banca describe ingress`: certificado, subredes públicas etiquetadas (`kubernetes.io/role/elb`). |
| `terraform destroy` se queda en la VPC | Quedó un ALB o una ENI de Kubernetes: desinstalar los charts y repetir. |
