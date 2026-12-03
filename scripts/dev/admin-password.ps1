# Muestra la contrasena del operador ADMIN del stack local. La genera cert-init al primer arranque
# (volumen "secretos"); no existe en el repositorio ni en la imagen.
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..\..')
docker compose exec -T cliente-service cat /run/secrets/app/banca.cliente.admin.contrasena
