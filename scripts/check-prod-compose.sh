#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
REGISTRY="ghcr.io/rafaelmat0s-dev/tqs-project-2026-p3g2/"

CD="$ROOT/.github/workflows/cd.yml"

prod_config() {
  docker compose --env-file /dev/null --project-directory "$ROOT" \
    -f "$ROOT/docker-compose.yml" -f "$ROOT/docker-compose.prod.yml" config --format json
}

CONFIG="$(IMAGE_TAG=check GRAFANA_ADMIN_PASSWORD=check-grafana prod_config)"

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
  ),
  (
    select($name == "grafana" and $svc.environment.GF_SECURITY_ADMIN_PASSWORD != "check-grafana")
    | "grafana: GF_SECURITY_ADMIN_PASSWORD must come from GRAFANA_ADMIN_PASSWORD"
  )
' <<< "$CONFIG")"

add_failure() {
  FAILURES="${FAILURES:+$FAILURES$'\n'}$1"
}

if IMAGE_TAG=check prod_config > /dev/null 2>&1; then
  add_failure "grafana: GRAFANA_ADMIN_PASSWORD must be required (no default admin password on the VM)"
fi

for dir in $(jq -r --arg infra "$ROOT/infra/" '
  .services[].volumes[]? | select(.type == "bind") | .source
  | select(startswith($infra)) | ltrimstr($infra) | split("/")[0]
' <<< "$CONFIG" | sort -u); do
  grep -qF "cp -r infra/$dir " "$CD" \
    || add_failure "cd.yml: must copy infra/$dir to the VM (a service mounts it)"
done

grep -qE '^ *secrets=".*\bGRAFANA_ADMIN_PASSWORD\b' "$CD" \
  || add_failure "cd.yml: must check GRAFANA_ADMIN_PASSWORD and write it to .env"

grep -qF 'labels: org.opencontainers.image.source=${{ github.server_url }}/${{ github.repository }}' "$CD" \
  || add_failure "cd.yml: images must carry org.opencontainers.image.source (links the GHCR package to the repository)"

if [ -n "$FAILURES" ]; then
  echo "$FAILURES" >&2
  exit 1
fi
echo "production compose: OK"
