#!/usr/bin/env bash
# Genera db/BaseDatos.sql a partir de las migraciones Flyway de cada servicio y de db/semilla/*.sql,
# asi el script entregable nunca se desincroniza del esquema real.
#
#   scripts/db/generate-basedatos.sh           regenera db/BaseDatos.sql
#   scripts/db/generate-basedatos.sh --check   falla si db/BaseDatos.sql no esta al dia (CI)
set -euo pipefail

raiz="$(cd "$(dirname "$0")/../.." && pwd)"
destino="$raiz/db/BaseDatos.sql"

# servicio:base:semilla
bases=(
  "cliente:clientes_db:clientes"
  "cuenta:cuentas_db:cuentas"
)

generar() {
  cat <<'EOF'
-- =============================================================================
-- BaseDatos.sql - esquema y datos de los casos de uso de banca-microservicios
--
-- ARCHIVO GENERADO por scripts/db/generate-basedatos.sh a partir de las migraciones
-- Flyway de cada servicio y de db/semilla/*.sql. No editar a mano.
--
-- Uso (PostgreSQL 16, con un rol que pueda crear bases):
--   psql -h localhost -U postgres -f db/BaseDatos.sql
--
-- Con docker compose no hace falta ejecutarlo: cada servicio crea su esquema con Flyway
-- al arrancar y la coleccion Postman crea los datos de los casos de uso por la API.
-- Para levantar los servicios sobre una base cargada con este script, arrancarlos con
-- SPRING_FLYWAY_BASELINE_ON_MIGRATE=true (Flyway toma la version 1 como linea base).
--
-- Una base de datos por microservicio (sin claves foraneas entre ellas): cuentas_db
-- conoce a los clientes por cliente_snapshot, que en ejecucion se alimenta por eventos.
-- El usuario administrador (operador) no se incluye: cliente-service lo crea al arrancar.
-- =============================================================================

\set ON_ERROR_STOP on

SELECT 'CREATE DATABASE clientes_db' WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'clientes_db')\gexec
SELECT 'CREATE DATABASE cuentas_db' WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'cuentas_db')\gexec
EOF

  for entrada in "${bases[@]}"; do
    IFS=: read -r servicio base semilla <<<"$entrada"
    local migraciones="$servicio-service/$servicio-boot/src/main/resources/db/migration"
    printf '\n-- =============================================================================\n'
    printf -- '-- %s (%s-service)\n' "$base" "$servicio"
    printf -- '-- =============================================================================\n'
    printf '\\connect %s\n\nBEGIN;\n' "$base"
    # Orden de version Flyway (V1, V2, ..., V10), no orden alfabetico
    while IFS= read -r archivo; do
      printf '\n-- ---- %s/%s\n\n' "$migraciones" "$archivo"
      tr -d '\r' <"$raiz/$migraciones/$archivo"
    done < <(cd "$raiz/$migraciones" && ls V*__*.sql | sort -V)
    printf '\n-- ---- db/semilla/%s.sql\n\n' "$semilla"
    tr -d '\r' <"$raiz/db/semilla/$semilla.sql"
    printf '\nCOMMIT;\n'
  done
}

if [[ "${1:-}" == "--check" ]]; then
  if ! diff -u "$destino" <(generar) >/dev/null; then
    echo "db/BaseDatos.sql esta desactualizado: ejecuta scripts/db/generate-basedatos.sh" >&2
    exit 1
  fi
  echo "db/BaseDatos.sql al dia"
else
  generar >"$destino"
  echo "Generado $destino"
fi
