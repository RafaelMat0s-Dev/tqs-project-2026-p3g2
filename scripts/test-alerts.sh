#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
image="$(sed -n 's/^ *image: *\(prom\/prometheus:[^ ]*\)$/\1/p' docker-compose.yml)"
docker run --rm --entrypoint promtool -v "$PWD/infra/prometheus:/etc/prometheus:ro" "$image" check config /etc/prometheus/prometheus.yml
docker run --rm --entrypoint promtool -v "$PWD/infra/prometheus:/etc/prometheus:ro" "$image" test rules /etc/prometheus/tests/alerts.test.yml
