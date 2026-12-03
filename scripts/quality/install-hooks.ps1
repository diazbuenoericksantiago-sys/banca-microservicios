# Activa los hooks versionados del repositorio (.githooks/).
$ErrorActionPreference = 'Stop'
Set-Location (git rev-parse --show-toplevel)
git config core.hooksPath .githooks
Write-Host 'Hooks activados: core.hooksPath=.githooks'
