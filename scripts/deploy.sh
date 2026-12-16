#!/usr/bin/env bash
set -euo pipefail

usage() {
  echo "usage: $0 <tag|--current> [--reset]" >&2
  exit 2
}

DEPLOY_DIR="${DEPLOY_DIR:-/opt/marazul}"
PROJECT="${PROJECT:-marazul}"
OVERLAYS="${OVERLAYS:-docker-compose.prod.yml}"
KEEP_FROM="${KEEP_FROM:-/opt/marazul/deployed-sha /opt/marazul/staging/deployed-sha}"
SMOKE_URL="${SMOKE_URL:-http://localhost}"
SCRIPTS="$(cd "$(dirname "$0")" && pwd)"
REGISTRY="ghcr.io/rafaelmat0s-dev/tqs-project-2026-p3g2"
STATE="$DEPLOY_DIR/deployed-sha"

[ $# -ge 1 ] || usage
TAG="$1"
shift
if [ "$TAG" = "--current" ]; then
  if [ ! -f "$STATE" ]; then
    echo "deploy: sem versão instalada ($STATE não existe)" >&2
    exit 1
  fi
  TAG="$(cat "$STATE")"
fi
case "$TAG" in "" | -*) usage ;; esac

RESET=false
for arg in "$@"; do
  case "$arg" in
    --reset) RESET=true ;;
    *) usage ;;
  esac
done

compose() {
  local tag="$1"
  shift
  local files=(-f "$DEPLOY_DIR/docker-compose.yml")
  local overlay
  for overlay in $OVERLAYS; do
    files+=(-f "$DEPLOY_DIR/$overlay")
  done
  IMAGE_TAG="$tag" docker compose -p "$PROJECT" --project-directory "$DEPLOY_DIR" "${files[@]}" "$@"
}

restore_config() {
  local saved="$DEPLOY_DIR/previous"
  [ -f "$saved/docker-compose.yml" ] || return 1
  local item
  for item in docker-compose.yml $OVERLAYS infra perf .env; do
    rm -rf "${DEPLOY_DIR:?}/$item" || return 1
    if [ -e "$saved/$item" ]; then
      cp -a "$saved/$item" "$DEPLOY_DIR/" || return 1
    fi
  done
}

start() {
  compose "$1" up -d --no-build --wait --wait-timeout 300 && "$SCRIPTS/smoke.sh" "$SMOKE_URL"
}

remove_old_images() {
  local keep files
  read -ra files <<< "$KEEP_FROM"
  keep="$(cat "${files[@]}" 2> /dev/null | tr '\n' ' ' || true)"
  docker images --format '{{.Repository}}:{{.Tag}}' \
    | grep -E "^$REGISTRY/(backend|frontend|simulator):" \
    | awk -F: -v keep=" $TAG $keep " 'index(keep, " " $NF " ") == 0' \
    | xargs -r docker rmi > /dev/null || true
}

PREVIOUS=""
[ -f "$STATE" ] && PREVIOUS="$(cat "$STATE")"

if [ "$RESET" = true ]; then
  echo "deploy: reset, removing the database"
  compose "${PREVIOUS:-$TAG}" down -v
fi

echo "deploy: starting $TAG"
if start "$TAG"; then
  echo "$TAG" > "$STATE"
  remove_old_images
  echo "deploy: $TAG is running"
  exit 0
fi

echo "deploy: $TAG failed" >&2
compose "$TAG" logs --no-color --tail 200 || true

if [ -z "$PREVIOUS" ]; then
  echo "deploy: sem versão anterior para rollback" >&2
elif [ "$PREVIOUS" = "$TAG" ]; then
  echo "deploy: a versão que falhou é a que estava instalada; sem rollback" >&2
elif ! restore_config; then
  echo "deploy: sem configuração anterior guardada; rollback falhou" >&2
elif start "$PREVIOUS"; then
  echo "deploy: rollback para $PREVIOUS" >&2
else
  echo "deploy: rollback falhou" >&2
fi
exit 1
