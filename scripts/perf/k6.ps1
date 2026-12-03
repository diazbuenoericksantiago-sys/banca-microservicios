# Ejecuta la prueba de carga k6 (perf/k6/movimientos.js) en un contenedor; no requiere instalar k6.
#
#   scripts/perf/k6.ps1                                   stack local (toma CA y contrasena de docker compose)
#   $env:BASE_URL='https://<alb>/api'; $env:ADMIN_CONTRASENA='...'; $env:RPS='150'; scripts/perf/k6.ps1
#
# Resumen en target/perf/resumen.json.
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..\..')
$raiz = (Get-Location).Path
New-Item -ItemType Directory -Force target/perf | Out-Null

$baseUrl = $env:BASE_URL
$contrasena = $env:ADMIN_CONTRASENA
$caCert = $env:CA_CERT
if (-not $baseUrl) {
  $puerto = if ($env:GATEWAY_PORT) { $env:GATEWAY_PORT } else { '8443' }
  $baseUrl = "https://banca.local:$puerto/api"
  docker compose exec -T gateway cat /etc/nginx/tls/ca.crt | Set-Content -Encoding ascii target/perf/ca.crt
  $caCert = 'target/perf/ca.crt'
  $contrasena = (docker compose exec -T cliente-service cat /run/secrets/app/banca.cliente.admin.contrasena).Trim()
}
if (-not $contrasena) { throw 'Define ADMIN_CONTRASENA' }

$ca = @()
if ($caCert) {
  Copy-Item $caCert target/perf/ca-k6.crt -Force -ErrorAction SilentlyContinue
  $ca = @('-v', "${raiz}/target/perf/ca-k6.crt:/ca.crt:ro", '-e', 'SSL_CERT_FILE=/ca.crt')
}
function Get-Valor($nombre, $defecto) { $v = [Environment]::GetEnvironmentVariable($nombre); if ($v) { $v } else { $defecto } }

docker run --rm -i `
  --add-host banca.local:host-gateway `
  -v "${raiz}/perf/k6:/scripts:ro" `
  -v "${raiz}/target/perf:/resultados" `
  @ca `
  -e "BASE_URL=$baseUrl" `
  -e "ADMIN_USUARIO=$(Get-Valor 'ADMIN_USUARIO' 'admin')" `
  -e "ADMIN_CONTRASENA=$contrasena" `
  -e "RPS=$(Get-Valor 'RPS' '40')" -e "DURACION=$(Get-Valor 'DURACION' '1m')" -e "CUENTAS=$(Get-Valor 'CUENTAS' '20')" `
  grafana/k6:2.4.0 run --summary-export /resultados/resumen.json /scripts/movimientos.js @args
exit $LASTEXITCODE
