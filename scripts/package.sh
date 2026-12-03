#!/usr/bin/env sh
# -----------------------------------------------------------------------------
# Empaqueta el entregable en dist/banca-microservicios.zip a partir del ultimo commit.
#
# Usa git archive: solo entran archivos versionados, nunca material local ignorado por git
# (.env, .quality.env, target/, grabaciones, configuracion del IDE, etc.).
#   sh scripts/package.sh
# -----------------------------------------------------------------------------
set -eu
cd "$(git rev-parse --show-toplevel)"

if [ -n "$(git status --porcelain)" ]; then
  echo "Hay cambios sin commit: el zip debe corresponder exactamente a un commit." >&2
  git status --short >&2
  exit 1
fi

nombre="banca-microservicios"
salida="dist/$nombre.zip"
mkdir -p dist
git archive --format=zip --prefix="$nombre/" -o "$salida" HEAD

# Defensa adicional: nada privado ni generado dentro del zip
prohibidos='(^|/)(\.env|\.quality\.env|backend\.hcl|terraform\.tfvars|[^/]*\.tfstate[^/]*)$|(^|/)(\.cowork|\.terraform|target|\.sonar)/'
if unzip -Z1 "$salida" | grep -Eq "$prohibidos"; then
  echo "El zip contiene archivos que no deben entregarse:" >&2
  unzip -Z1 "$salida" | grep -E "$prohibidos" >&2
  rm -f "$salida"
  exit 1
fi

echo "Entregable: $salida ($(unzip -Z1 "$salida" | grep -vc '/$') archivos, commit $(git rev-parse --short HEAD))"
