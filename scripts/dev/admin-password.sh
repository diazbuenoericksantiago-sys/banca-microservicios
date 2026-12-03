#!/usr/bin/env bash
# Muestra la contrasena del operador ADMIN del stack local. La genera cert-init al primer arranque
# (volumen "secretos"); no existe en el repositorio ni en la imagen.
set -euo pipefail
cd "$(dirname "$0")/../.."
MSYS_NO_PATHCONV=1 docker compose exec -T cliente-service cat /run/secrets/app/banca.cliente.admin.contrasena
echo
