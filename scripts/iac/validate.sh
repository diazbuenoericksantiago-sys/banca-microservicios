#!/usr/bin/env sh
# -----------------------------------------------------------------------------
# Valida la infraestructura como codigo sin instalar nada (todo corre en contenedores):
#   1. terraform fmt / init (sin backend) / validate      bootstrap y envs/demo
#   2. tflint con el ruleset de AWS
#   3. helm lint --strict y render de los charts con valores de ejemplo (deploy/helm/*/ci)
#   4. kubeconform: manifiestos renderizados contra el esquema de Kubernetes y de los CRD
#   5. trivy config: Terraform (incluidos los modulos de terceros) y manifiestos, severidad media o superior
#
#   sh scripts/iac/validate.sh            todo
#   sh scripts/iac/validate.sh --render   solo renderiza los charts en target/iac/rendered (lo usa el gate)
# -----------------------------------------------------------------------------
set -eu

ROOT="$(git rev-parse --show-toplevel)"
cd "$ROOT"
export MSYS_NO_PATHCONV=1

TERRAFORM_IMAGE=hashicorp/terraform:1.17.3
TFLINT_IMAGE=ghcr.io/terraform-linters/tflint:v0.66.0
HELM_IMAGE=alpine/helm:4.3.2
KUBECONFORM_IMAGE=ghcr.io/yannh/kubeconform:v0.8.0
TRIVY_IMAGE=aquasec/trivy:0.77.0
KUBERNETES_VERSION=1.36.0

SALIDA=target/iac
mkdir -p "$SALIDA/rendered" "$SALIDA/cache/terraform" "$SALIDA/cache/tflint" "$SALIDA/cache/trivy"

# En Linux los contenedores escriben con el usuario actual (sin archivos de root en el workspace)
USUARIO=""
if [ "$(uname -s)" = "Linux" ]; then
  USUARIO="--user $(id -u):$(id -g)"
fi
correr() {
  imagen=$1
  shift
  # shellcheck disable=SC2086
  docker run --rm $USUARIO -e HOME=/tmp -v "$ROOT:/repo" -w /repo "$imagen" "$@"
}

step() { printf '\n\033[1;34m==> %s\033[0m\n' "$1"; }

renderizar() {
  step "Helm: lint --strict y render"
  for svc in cliente cuenta; do
    valores="-f deploy/helm/banca-service/values-$svc.yaml -f deploy/helm/banca-service/ci/$svc-entorno.yaml"
    # shellcheck disable=SC2086
    correr "$HELM_IMAGE" lint --strict deploy/helm/banca-service $valores
    # shellcheck disable=SC2086
    correr "$HELM_IMAGE" template "$svc-service" deploy/helm/banca-service -n banca \
      --kube-version "$KUBERNETES_VERSION" $valores > "$SALIDA/rendered/$svc-service.yaml"
  done
  correr "$HELM_IMAGE" lint --strict deploy/helm/banca-platform -f deploy/helm/banca-platform/ci/entorno.yaml
  correr "$HELM_IMAGE" template banca-platform deploy/helm/banca-platform -n banca \
    --kube-version "$KUBERNETES_VERSION" -f deploy/helm/banca-platform/ci/entorno.yaml > "$SALIDA/rendered/banca-platform.yaml"
}

renderizar
if [ "${1:-}" = "--render" ]; then
  exit 0
fi

step "Terraform: fmt, init y validate"
correr "$TERRAFORM_IMAGE" -chdir=deploy/terraform fmt -recursive -check -diff
# La cache de proveedores se monta en init y en validate (.terraform/providers apunta a ella)
terraform_con_cache() {
  # shellcheck disable=SC2086
  docker run --rm $USUARIO -e HOME=/tmp -e TF_IN_AUTOMATION=1 -e TF_PLUGIN_CACHE_DIR=/cache \
    -v "$ROOT:/repo" -v "$ROOT/$SALIDA/cache/terraform:/cache" -w /repo "$TERRAFORM_IMAGE" "$@"
}
for raiz in bootstrap envs/demo; do
  terraform_con_cache -chdir="deploy/terraform/$raiz" init -backend=false -input=false -no-color > /dev/null
  terraform_con_cache -chdir="deploy/terraform/$raiz" validate -no-color
done

step "tflint (ruleset de AWS)"
# tflint --init descarga el plugin desde la API de GitHub. En CI la IP del runner agota el limite anonimo, asi que
# se pasa GITHUB_TOKEN si existe (docker no define la variable en el contenedor cuando no esta en el entorno).
docker run --rm $USUARIO -e HOME=/tmp -e TFLINT_PLUGIN_DIR=/plugins -e GITHUB_TOKEN \
  -v "$ROOT:/repo" -v "$ROOT/$SALIDA/cache/tflint:/plugins" -w /repo/deploy/terraform --entrypoint sh "$TFLINT_IMAGE" \
  -c 'tflint --init --config /repo/deploy/terraform/.tflint.hcl > /dev/null && tflint --recursive --config /repo/deploy/terraform/.tflint.hcl --format compact'

step "kubeconform (Kubernetes $KUBERNETES_VERSION + CRD)"
correr "$KUBECONFORM_IMAGE" -strict -summary -kubernetes-version "$KUBERNETES_VERSION" \
  -schema-location default \
  -schema-location 'https://raw.githubusercontent.com/datreeio/CRDs-catalog/main/{{.Group}}/{{.ResourceKind}}_{{.ResourceAPIVersion}}.json' \
  "$SALIDA/rendered"

step "trivy config (severidad media o superior)"
for destino in deploy/terraform "$SALIDA/rendered"; do
  # shellcheck disable=SC2086
  docker run --rm $USUARIO -e HOME=/tmp -v "$ROOT:/repo" -v "$ROOT/$SALIDA/cache/trivy:/cache" -w /repo "$TRIVY_IMAGE" \
    config --quiet --cache-dir /cache --exit-code 1 --severity MEDIUM,HIGH,CRITICAL \
    --ignorefile .trivyignore.yaml --skip-dirs '**/examples' "$destino"
done

printf '\n\033[1;32m[IaC] OK: formato, validacion, lint, esquemas y escaneo sin hallazgos de severidad media o superior.\033[0m\n'
