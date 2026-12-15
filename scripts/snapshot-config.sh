#!/usr/bin/env bash
# Guarda a configuração instalada antes de o CD a substituir; o rollback do deploy.sh repõe-a.
# O .env tem os segredos: fica só na VM, numa pasta 700, e nunca é artefacto.
set -euo pipefail

DEPLOY_DIR="${DEPLOY_DIR:-/opt/marazul}"
umask 077
rm -rf "$DEPLOY_DIR/previous"
mkdir -p "$DEPLOY_DIR/previous"
for item in docker-compose.yml docker-compose.prod.yml infra .env; do
  if [ -e "$DEPLOY_DIR/$item" ]; then
    cp -a "$DEPLOY_DIR/$item" "$DEPLOY_DIR/previous/"
  fi
done
