# Ejecuta la coleccion Postman contra el stack local (docker compose up) con Newman.
# Verifica TLS con la CA local (no usa --insecure). Reporte JUnit en target/e2e/newman.xml.
#   scripts/e2e/newman.ps1 [opciones extra de newman]
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..\..')

$salida = 'target/e2e'
New-Item -ItemType Directory -Force $salida | Out-Null
docker compose exec -T gateway cat /etc/nginx/tls/ca.crt | Set-Content -Encoding ascii "$salida/ca.crt"
$contrasena = (docker compose exec -T cliente-service cat /run/secrets/app/banca.cliente.admin.contrasena).Trim()
$puerto = if ($env:GATEWAY_PORT) { $env:GATEWAY_PORT } else { '8443' }

npx --yes newman@6.2.3 run postman/banca-microservicios.postman_collection.json `
  --environment postman/local.postman_environment.json `
  --env-var "adminContrasena=$contrasena" `
  --env-var "puerto=$puerto" `
  --ssl-extra-ca-certs "$salida/ca.crt" `
  --reporters cli,junit --reporter-junit-export "$salida/newman.xml" `
  @args
exit $LASTEXITCODE
