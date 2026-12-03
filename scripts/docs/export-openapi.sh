#!/usr/bin/env bash
# Exporta los contratos OpenAPI de los servicios levantados (docker compose up) a docs/openapi/.
# Verifica TLS con la CA local del stack (--ssl-no-revoke: la CA local no publica CRL; curl de Windows la exige).
set -euo pipefail
cd "$(dirname "$0")/../.."
export MSYS_NO_PATHCONV=1
base="https://localhost:${GATEWAY_PORT:-8443}/docs"
mkdir -p target docs/openapi
docker compose exec -T gateway cat /etc/nginx/tls/ca.crt >target/ca-docs.crt
for servicio in clientes:cliente cuentas:cuenta; do
  ruta="${servicio%%:*}"
  nombre="${servicio##*:}"
  curl -fsS --ssl-no-revoke --cacert target/ca-docs.crt "$base/$ruta/v3/api-docs.yaml" -o "docs/openapi/$nombre-service.yaml"
  echo "docs/openapi/$nombre-service.yaml"
done
