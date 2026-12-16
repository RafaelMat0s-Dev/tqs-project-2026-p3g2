#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 1 ] || [ -z "${GITHUB_REPOSITORY:-}" ]; then
  echo "usage: GITHUB_REPOSITORY=owner/repo $0 <dev-sha>" >&2
  exit 2
fi

sha="$1"
runs="$(gh api "repos/$GITHUB_REPOSITORY/actions/workflows/staging.yml/runs?head_sha=$sha&per_page=50" \
  --jq '.workflow_runs[] | "\(.id) \(.status) \(.conclusion)"')"

while read -r id status conclusion; do
  [ -n "$id" ] || continue
  if [ "$status" != "completed" ]; then
    echo "pending $id"
    exit 0
  fi
  k6="$(gh api "repos/$GITHUB_REPOSITORY/actions/runs/$id/jobs" \
    --jq '[.jobs[] | select(.name == "k6-staging") | .conclusion][0] // "absent"')"
  if [ "$conclusion" = "success" ] && [ "$k6" = "success" ]; then
    echo "pass $id"
    exit 0
  fi
  if [ "$conclusion" = "skipped" ] || { [ "$conclusion" = "success" ] && [ "$k6" != "success" ]; }; then
    continue
  fi
  echo "fail $id $k6"
  exit 0
done <<< "$runs"

echo "none"
