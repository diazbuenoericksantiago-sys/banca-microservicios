#!/usr/bin/env bash
# Ejecuta la prueba de carga k6 (perf/k6/movimientos.js) en un contenedor; no requiere instalar k6.
#
#   scripts/perf/k6.sh                                   stack local (toma CA y contrasena de docker compose)
#   BASE_URL=https://<alb>/api ADMIN_CONTRASENA=... [CA_CERT=ca.pem] RPS=150 DURACION=5m scripts/perf/k6.sh
#
# Resumen en target/perf/resumen.json.
set -euo pipefail
cd "$(dirname "$0")/../.."
export MSYS_NO_PATHCONV=1
raiz="$(pwd -W 2>/dev/null || pwd)"
mkdir -p target/perf

if [[ -z "${BASE_URL:-}" ]]; then
  BASE_URL="https://banca.local:${GATEWAY_PORT:-8443}/api"
  docker compose exec -T gateway cat /etc/nginx/tls/ca.crt >target/perf/ca.crt
  CA_CERT=target/perf/ca.crt
  ADMIN_CONTRASENA="$(docker compose exec -T cliente-service cat /run/secrets/app/banca.cliente.admin.contrasena)"
fi
: "${ADMIN_CONTRASENA:?Define ADMIN_CONTRASENA}"

ca=()
if [[ -n "${CA_CERT:-}" ]]; then
  cp "$CA_CERT" target/perf/ca-k6.crt 2>/dev/null || true
  ca=(-v "$raiz/target/perf/ca-k6.crt:/ca.crt:ro" -e SSL_CERT_FILE=/ca.crt)
fi

docker run --rm -i \
  --add-host banca.local:host-gateway \
  -v "$raiz/perf/k6:/scripts:ro" \
  -v "$raiz/target/perf:/resultados" \
  "${ca[@]}" \
  -e BASE_URL="$BASE_URL" \
  -e ADMIN_USUARIO="${ADMIN_USUARIO:-admin}" \
  -e ADMIN_CONTRASENA="$ADMIN_CONTRASENA" \
  -e RPS="${RPS:-40}" -e DURACION="${DURACION:-1m}" -e CUENTAS="${CUENTAS:-20}" \
  grafana/k6:2.4.0 run --summary-export /resultados/resumen.json /scripts/movimientos.js "$@"
