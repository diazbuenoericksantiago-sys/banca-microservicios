#!/usr/bin/env sh
# Activa los hooks versionados del repositorio (.githooks/).
set -eu
cd "$(git rev-parse --show-toplevel)"
git config core.hooksPath .githooks
chmod +x .githooks/* scripts/quality/*.sh 2>/dev/null || true
echo "Hooks activados: core.hooksPath=.githooks"
