#!/usr/bin/env sh
# -----------------------------------------------------------------------------
# Gate de calidad del proyecto.
#
#   --staged : modo pre-commit. Ejecuta Maven/Sonar si cambio codigo o build y
#              Snyk solo sobre los ambitos tocados por los archivos en stage.
#   --full   : ejecuta todos los analisis (uso manual / antes de entregar).
#
# Politica: cobertura unitaria >= 80 % (lineas y ramas) y CERO hallazgos de
# severidad media o superior en SonarQube y Snyk. Ver docs/calidad.md.
# -----------------------------------------------------------------------------
set -eu

MODE="${1:---staged}"
ROOT="$(git rev-parse --show-toplevel)"
cd "$ROOT"

# Variables locales (SONAR_TOKEN, SONAR_HOST_URL). Archivo ignorado por git.
if [ -f .quality.env ]; then
  set -a
  . ./.quality.env
  set +a
fi
SONAR_HOST_URL="${SONAR_HOST_URL:-http://localhost:9000}"
SNYK="npx --yes snyk"

step() { printf '\n\033[1;34m==> %s\033[0m\n' "$1"; }
fail() { printf '\n\033[1;31m[GATE] %s\033[0m\n' "$1" >&2; exit 1; }

if [ "$MODE" = "--full" ]; then
  CHANGED="pom.xml
x.java
deploy/terraform/x
deploy/helm/x
Dockerfile"
else
  CHANGED="$(git diff --cached --name-only --diff-filter=ACMRD)"
  [ -z "$CHANGED" ] && exit 0
fi

changed() { printf '%s\n' "$CHANGED" | grep -Eq "$1"; }

# --- 1. Formato, pruebas unitarias, cobertura >= 80 % y SonarQube -------------
if changed '\.java$|(^|/)pom\.xml$|src/(main|test)/resources/'; then
  step "Verificando que SonarQube este disponible en $SONAR_HOST_URL"
  curl -sf "$SONAR_HOST_URL/api/system/status" | grep -q '"status":"UP"' ||
    fail "SonarQube no esta arriba. Ejecuta: docker compose --profile quality up -d sonarqube"
  [ -n "${SONAR_TOKEN:-}" ] || fail "Falta SONAR_TOKEN en .quality.env (ejecuta scripts/quality/sonar-setup.ps1)."

  step "Spotless + pruebas unitarias + cobertura JaCoCo >= 80 % + analisis SonarQube"
  ./mvnw -B -ntp verify -DskipITs sonar:sonar \
    -Dsonar.host.url="$SONAR_HOST_URL" -Dsonar.token="$SONAR_TOKEN" ||
    fail "Fallo de formato, pruebas, cobertura < 80 % o quality gate de Sonar."

  step "SonarQube: sin issues ni hotspots de severidad media o superior"
  node scripts/quality/sonar-check.mjs || fail "SonarQube reporta hallazgos de severidad media o superior."
fi

# --- 2. Snyk selectivo (cuota del plan gratuito) -----------------------------
if changed '(^|/)pom\.xml$'; then
  step "Snyk Open Source (dependencias Maven)"
  # En Windows, Snyk invoca "mvnw.cmd" sin ruta a traves de cmd. Si cmd tiene desactivada la busqueda en el
  # directorio actual (NoDefaultCurrentDirectoryInExePath, endurecimiento del sistema), se usa el mvn global.
  opciones_mvn=""
  if [ -n "${NoDefaultCurrentDirectoryInExePath:-}" ] && command -v mvn > /dev/null 2>&1; then
    opciones_mvn="--maven-skip-wrapper"
  fi
  # shellcheck disable=SC2086 # opciones_mvn vacio no debe convertirse en un argumento
  $SNYK test --maven-aggregate-project $opciones_mvn --severity-threshold=medium ||
    fail "Snyk detecto vulnerabilidades de severidad media o superior en dependencias."
fi

# Nota: el SAST del codigo Java lo cubre SonarQube (paso 1) y CodeQL en CI.
# Snyk Code no esta habilitado en la organizacion por decision del equipo.

if changed '^deploy/(terraform|helm)/|^\.trivyignore\.yaml$|^scripts/iac/'; then
  step "IaC: terraform validate, tflint, helm lint, kubeconform y trivy"
  sh scripts/iac/validate.sh ||
    fail "La infraestructura como codigo no paso la validacion o trivy reporta hallazgos de severidad media o superior."

  # Solo el codigo propio: sin los modulos descargados en .terraform; los charts, ya renderizados
  step "Snyk IaC (Terraform/Helm)"
  directorios="$(find deploy/terraform -name '*.tf' -not -path '*/.terraform/*' -exec dirname {} \; | sort -u | tr '\n' ' ')"
  # shellcheck disable=SC2086
  $SNYK iac test $directorios target/iac/rendered --detection-depth=1 --severity-threshold=medium ||
    fail "Snyk IaC detecto configuraciones inseguras de severidad media o superior."
fi

if changed '(^|/)Dockerfile'; then
  # Un unico Dockerfile parametrizado (deploy/docker/Dockerfile) construye ambos servicios
  for svc in cliente cuenta; do
    step "Snyk Container ($svc-service)"
    docker build -q -f deploy/docker/Dockerfile --build-arg SERVICIO="$svc" -t "banca/$svc-service:gate" . >/dev/null ||
      fail "No se pudo construir la imagen de $svc-service."
    $SNYK container test "banca/$svc-service:gate" --file=deploy/docker/Dockerfile --severity-threshold=medium ||
      fail "Snyk Container detecto vulnerabilidades de severidad media o superior en $svc-service."
  done
fi

printf '\n\033[1;32m[GATE] OK: cobertura >= 80 %% y sin hallazgos de severidad media o superior.\033[0m\n'
