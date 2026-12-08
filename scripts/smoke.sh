#!/usr/bin/env bash
set -euo pipefail

if [ $# -ne 1 ]; then
  echo "usage: $0 <base_url>" >&2
  exit 2
fi

BASE="${1%/}"

fail() {
  echo "smoke: $1" >&2
  exit 1
}

get() {
  curl -fsS --max-time 5 "$BASE$1"
}

get / > /dev/null || fail "GET / failed"
grep -q '"status":"UP"' <<< "$(get /actuator/health/readiness)" || fail "GET /actuator/health/readiness is not UP"
get /v3/api-docs > /dev/null || fail "GET /v3/api-docs failed"

for _ in $(seq 1 60); do
  if get /api/telemetry/vehicles/B-01 > /dev/null 2>&1; then
    echo "smoke: OK ($BASE)"
    exit 0
  fi
  sleep 1
done
fail "telemetry for B-01 did not become available within 60 s"
