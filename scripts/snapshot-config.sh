#!/usr/bin/env bash
# Guarda a configuração instalada antes de o CD a substituir; o rollback do deploy.sh repõe-a.
# O .env tem os segredos: fica só na VM, numa pasta 700, e nunca é artefacto.
# A cópia fica associada à versão instalada (previous/sha): se já corresponde a deployed-sha, não se refaz,
# para que um CD falhado antes do deploy.sh não a sobrescreva com a configuração nova.
set -euo pipefail

DEPLOY_DIR="${DEPLOY_DIR:-/opt/marazul}"
[ -f "$DEPLOY_DIR/deployed-sha" ] || exit 0
installed="$(cat "$DEPLOY_DIR/deployed-sha")"
if [ -f "$DEPLOY_DIR/previous/sha" ] && [ "$(cat "$DEPLOY_DIR/previous/sha")" = "$installed" ]; then
  exit 0
fi
umask 077
rm -rf "$DEPLOY_DIR/previous.new"
mkdir -p "$DEPLOY_DIR/previous.new"
for item in docker-compose.yml docker-compose.prod.yml infra .env; do
  if [ -e "$DEPLOY_DIR/$item" ]; then
    cp -a "$DEPLOY_DIR/$item" "$DEPLOY_DIR/previous.new/"
  fi
done
echo "$installed" > "$DEPLOY_DIR/previous.new/sha"
rm -rf "$DEPLOY_DIR/previous"
mv "$DEPLOY_DIR/previous.new" "$DEPLOY_DIR/previous"
