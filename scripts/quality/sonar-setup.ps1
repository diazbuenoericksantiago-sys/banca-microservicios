# -----------------------------------------------------------------------------
# Configura el SonarQube local (docker compose --profile quality up -d sonarqube):
#   1. Cambia la contrasena por defecto del admin (la ingresa la persona).
#   2. Crea el proyecto, el quality gate "Banca-Gate" y un token de usuario.
#   3. Guarda SONAR_HOST_URL y SONAR_TOKEN en .quality.env (ignorado por git).
# -----------------------------------------------------------------------------
$ErrorActionPreference = 'Stop'
Set-Location (git rev-parse --show-toplevel)

$hostUrl = if ($env:SONAR_HOST_URL) { $env:SONAR_HOST_URL } else { 'http://localhost:9000' }
$project = 'banca-microservicios'
$gate    = 'Banca-Gate'

function Get-AuthHeader([pscredential]$cred) {
    $pair  = "{0}:{1}" -f $cred.UserName, $cred.GetNetworkCredential().Password
    @{ Authorization = 'Basic ' + [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($pair)) }
}

function Invoke-Sonar([string]$path, [hashtable]$body, [pscredential]$cred) {
    Invoke-RestMethod -Method Post -Uri "$hostUrl$path" -Body $body -Headers (Get-AuthHeader $cred)
}

# true si SonarQube acepta las credenciales (api/authentication/validate responde {"valid": true|false}).
function Test-SonarCredencial([pscredential]$cred) {
    if (-not $cred) { return $false }
    try { return [bool](Invoke-RestMethod -Uri "$hostUrl/api/authentication/validate" -Headers (Get-AuthHeader $cred)).valid }
    catch { return $false }
}

$ayudaReinicio = 'Si no conoces la contrasena actual, reinicia el SonarQube local (se pierden sus datos): ' +
    'docker compose --profile quality rm -sf sonarqube; ' +
    'docker volume rm banca_sonarqube_data banca_sonarqube_extensions banca_sonarqube_logs; ' +
    'y vuelve a levantarlo.'

# Mensaje legible de un error de la API ({"errors":[{"msg":"..."}]}) en lugar del generico "(400) Solicitud incorrecta".
function Get-SonarError($errorRecord) {
    $detalle = $errorRecord.ErrorDetails.Message
    if ($detalle) {
        try { return (($detalle | ConvertFrom-Json).errors | ForEach-Object { $_.msg }) -join ' ' } catch { return $detalle }
    }
    return $errorRecord.Exception.Message
}

function Get-SonarStatus($errorRecord) {
    $respuesta = $errorRecord.Exception.Response
    if ($respuesta) { return [int]$respuesta.StatusCode }
    return 0
}

# Politica de contrasenas de SonarQube: se valida antes de enviarla para dar un mensaje claro.
function Get-FaltasContrasena([string]$p) {
    $faltas = @()
    if ($p.Length -lt 12)          { $faltas += 'al menos 12 caracteres' }
    if ($p -cnotmatch '[A-Z]')     { $faltas += 'una mayuscula' }
    if ($p -cnotmatch '[a-z]')     { $faltas += 'una minuscula' }
    if ($p -notmatch '[0-9]')      { $faltas += 'un numero' }
    if ($p -notmatch '[^A-Za-z0-9]') { $faltas += 'un caracter especial' }
    return ,$faltas
}

Write-Host "Esperando a SonarQube en $hostUrl ..."
for ($i = 0; $i -lt 60; $i++) {
    try { if ((Invoke-RestMethod "$hostUrl/api/system/status").status -eq 'UP') { break } } catch { }
    Start-Sleep -Seconds 5
}

$isDefault = Read-Host 'La contrasena del admin sigue siendo la de fabrica (admin)? [S/n]'
if ($isDefault -ne 'n') {
    $default = [pscredential]::new('admin', (ConvertTo-SecureString 'admin' -AsPlainText -Force))
    if (-not (Test-SonarCredencial $default)) {
        throw ('El admin ya no tiene la contrasena de fabrica. Vuelve a ejecutar el script y responde "n". ' + $ayudaReinicio)
    }
    Write-Host 'La nueva contrasena necesita al menos 12 caracteres, con mayuscula, minuscula, numero y caracter especial.'
    while ($true) {
        $new1 = Read-Host 'Nueva contrasena para admin' -AsSecureString
        $new2 = Read-Host 'Repite la nueva contrasena' -AsSecureString
        $p1 = [Net.NetworkCredential]::new('', $new1).Password
        $p2 = [Net.NetworkCredential]::new('', $new2).Password
        if ($p1 -cne $p2) { Write-Host 'Las contrasenas no coinciden. Intenta de nuevo.'; continue }
        $faltas = Get-FaltasContrasena $p1
        if ($faltas.Count -gt 0) { Write-Host ('A la contrasena le falta: ' + ($faltas -join ', ') + '. Intenta de nuevo.'); continue }
        try {
            Invoke-Sonar '/api/users/change_password' @{ login = 'admin'; previousPassword = 'admin'; password = $p1 } $default | Out-Null
            break
        } catch {
            if ((Get-SonarStatus $_) -eq 401) {
                throw ('El admin ya no tiene la contrasena de fabrica. Vuelve a ejecutar el script y responde "n". ' + $ayudaReinicio)
            }
            Write-Host ('SonarQube rechazo la contrasena: ' + (Get-SonarError $_) + ' Intenta de nuevo.')
        }
    }
    $p1 = $null; $p2 = $null
    $cred = [pscredential]::new('admin', $new1)
    Write-Host 'Contrasena de admin actualizada.'
} else {
    for ($intento = 1; ; $intento++) {
        $cred = Get-Credential -UserName 'admin' -Message 'Credenciales actuales del admin de SonarQube'
        if (-not $cred) { throw 'Cancelado: no se ingresaron credenciales.' }
        if (Test-SonarCredencial $cred) { break }
        if ($intento -ge 3) { throw ('SonarQube rechazo las credenciales tres veces. ' + $ayudaReinicio) }
        Write-Host 'Usuario o contrasena incorrectos. Intenta de nuevo.'
    }
}

try { Invoke-Sonar '/api/projects/create' @{ project = $project; name = $project } $cred | Out-Null } catch { Write-Host ('Proyecto: ' + (Get-SonarError $_)) }
try { Invoke-Sonar '/api/qualitygates/create' @{ name = $gate } $cred | Out-Null } catch { Write-Host ('Quality gate: ' + (Get-SonarError $_)) }

# Condiciones (modo MQR primero; si no existe la metrica, modo estandar).
$conditions = @(
    @{ mqr = 'software_quality_security_rating';        std = 'security_rating';          op = 'GT'; error = '2'  },
    @{ mqr = 'software_quality_reliability_rating';     std = 'reliability_rating';       op = 'GT'; error = '2'  },
    @{ mqr = 'software_quality_maintainability_rating'; std = 'sqale_rating';             op = 'GT'; error = '1'  },
    @{ mqr = 'coverage';                                std = 'coverage';                 op = 'LT'; error = '80' },
    @{ mqr = 'duplicated_lines_density';                std = 'duplicated_lines_density'; op = 'GT'; error = '3'  }
)
foreach ($c in $conditions) {
    try {
        Invoke-Sonar '/api/qualitygates/create_condition' @{ gateName = $gate; metric = $c.mqr; op = $c.op; error = $c.error } $cred | Out-Null
    } catch {
        try { Invoke-Sonar '/api/qualitygates/create_condition' @{ gateName = $gate; metric = $c.std; op = $c.op; error = $c.error } $cred | Out-Null }
        catch { Write-Host ("Condicion $($c.std): " + (Get-SonarError $_)) }
    }
}
Invoke-Sonar '/api/qualitygates/select' @{ gateName = $gate; projectKey = $project } $cred | Out-Null

$tokenName = 'precommit-' + (Get-Date -Format 'yyyyMMddHHmmss')
$token = (Invoke-Sonar '/api/user_tokens/generate' @{ name = $tokenName; type = 'USER_TOKEN' } $cred).token

@"
SONAR_HOST_URL=$hostUrl
SONAR_TOKEN=$token
"@ | Set-Content -Path .quality.env -Encoding ascii

Write-Host "Listo: quality gate '$gate' asignado a '$project' y token guardado en .quality.env"
