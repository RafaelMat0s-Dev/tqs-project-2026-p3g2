#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
REGISTRY="ghcr.io/rafaelmat0s-dev/tqs-project-2026-p3g2/"

CONFIG="$(IMAGE_TAG=check docker compose --project-directory "$ROOT" \
  -f "$ROOT/docker-compose.yml" -f "$ROOT/docker-compose.prod.yml" config --format json)"

FAILURES="$(jq -r --arg registry "$REGISTRY" '
  .services | to_entries[] | .key as $name | .value as $svc |
  (
    ($svc.ports // [])[] | select(($name != "frontend") or (.published != "80") or (.target != 80))
    | "\($name): only the frontend may publish a port, and only 80:80 (found \(.published):\(.target))"
  ),
  (
    select($name == "frontend" and (($svc.ports // []) | length) != 1)
    | "frontend: must publish exactly one port (80:80)"
  ),
  (
    select(($name | IN("backend", "frontend", "simulator"))
      and (($svc.image // "") | (startswith($registry + $name + ":") and endswith(":check")) | not))
    | "\($name): image must be \($registry)\($name):${IMAGE_TAG} (found \($svc.image // "none"))"
  ),
  (
    select(($name | IN("backend", "frontend", "simulator")) and ($svc.build != null))
    | "\($name): must not have build (the VM only pulls images)"
  ),
  (
    select($svc.restart != "unless-stopped")
    | "\($name): restart must be unless-stopped"
  ),
  (
    select(($svc.logging.driver != "json-file")
      or ($svc.logging.options["max-size"] != "10m")
      or ($svc.logging.options["max-file"] != "3"))
    | "\($name): logging must be json-file with max-size 10m and max-file 3"
  ),
  (
    select($name == "backend" and $svc.environment.MARAZUL_PAYMENT_SIMULATED != "true")
    | "backend: MARAZUL_PAYMENT_SIMULATED must be \"true\""
  ),
  (
    select($name == "backend" and $svc.environment.MARAZUL_SECURITY_COOKIE_SECURE != "false")
    | "backend: MARAZUL_SECURITY_COOKIE_SECURE must be \"false\""
  ),
  (
    select($name == "backend" and ($svc.mem_limit == null))
    | "backend: mem_limit must be set"
  )
' <<< "$CONFIG")"

if [ -n "$FAILURES" ]; then
  echo "$FAILURES" >&2
  exit 1
fi
echo "production compose: OK"
