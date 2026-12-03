#!/bin/bash
# Una base por microservicio y dos usuarios por base:
#   <servicio>_owner  dueno del esquema; solo lo usa Flyway para migrar (DDL).
#   <servicio>_app    usuario de la aplicacion; solo DML sobre las tablas (sin DDL).
set -euo pipefail

leer() { tr -d '\n' < "/run/secrets/$1"; }

crear() {
  local base=$1 servicio=$2
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres \
    -v base="$base" -v owner="${servicio}_owner" -v app="${servicio}_app" \
    -v owner_pw="$(leer "${servicio}-owner-password")" -v app_pw="$(leer "${servicio}-app-password")" <<'SQL'
CREATE ROLE :"owner" LOGIN PASSWORD :'owner_pw';
CREATE ROLE :"app" LOGIN PASSWORD :'app_pw' CONNECTION LIMIT 60;
CREATE DATABASE :"base" OWNER :"owner";
REVOKE ALL ON DATABASE :"base" FROM PUBLIC;
GRANT CONNECT ON DATABASE :"base" TO :"owner", :"app";
\connect :"base"
ALTER SCHEMA public OWNER TO :"owner";
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO :"app";
ALTER DEFAULT PRIVILEGES FOR ROLE :"owner" IN SCHEMA public
  GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO :"app";
ALTER DEFAULT PRIVILEGES FOR ROLE :"owner" IN SCHEMA public
  GRANT USAGE, SELECT ON SEQUENCES TO :"app";
SQL
}

crear clientes_db cliente
crear cuentas_db cuenta
