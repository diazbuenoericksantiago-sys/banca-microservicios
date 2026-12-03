#!/usr/bin/env bash
# Ejecuta la coleccion Postman contra el stack local (docker compose up) con Newman.
# Verifica TLS con la CA local (no usa --insecure). Reporte JUnit en target/e2e/newman.xml.
#   scripts/e2e/newman.sh [opciones extra de newman]
set -euo pipefail
cd "$(dirname "$0")/../.."
export MSYS_NO_PATHCONV=1

salida=target/e2e
mkdir -p "$salida"
docker compose exec -T gateway cat /etc/nginx/tls/ca.crt >"$salida/ca.crt"
contrasena="$(docker compose exec -T cliente-service cat /run/secrets/app/banca.cliente.admin.contrasena)"

npx --yes newman@6.2.3 run postman/banca-microservicios.postman_collection.json \
  --environment postman/local.postman_environment.json \
  --env-var "adminContrasena=$contrasena" \
  --env-var "puerto=${GATEWAY_PORT:-8443}" \
  --ssl-extra-ca-certs "$salida/ca.crt" \
  --reporters cli,junit --reporter-junit-export "$salida/newman.xml" \
  "$@"
