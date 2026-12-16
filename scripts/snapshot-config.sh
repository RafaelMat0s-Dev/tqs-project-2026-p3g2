#!/usr/bin/env bash
set -euo pipefail

DEPLOY_DIR="${DEPLOY_DIR:-/opt/marazul}"
OVERLAYS="${OVERLAYS:-docker-compose.prod.yml}"
[ -f "$DEPLOY_DIR/deployed-sha" ] || exit 0
installed="$(cat "$DEPLOY_DIR/deployed-sha")"
if [ -f "$DEPLOY_DIR/previous/sha" ] && [ "$(cat "$DEPLOY_DIR/previous/sha")" = "$installed" ]; then
  exit 0
fi
umask 077
rm -rf "$DEPLOY_DIR/previous.new"
mkdir -p "$DEPLOY_DIR/previous.new"
for item in docker-compose.yml $OVERLAYS infra perf .env; do
  if [ -e "$DEPLOY_DIR/$item" ]; then
    cp -a "$DEPLOY_DIR/$item" "$DEPLOY_DIR/previous.new/"
  fi
done
echo "$installed" > "$DEPLOY_DIR/previous.new/sha"
rm -rf "$DEPLOY_DIR/previous"
mv "$DEPLOY_DIR/previous.new" "$DEPLOY_DIR/previous"
