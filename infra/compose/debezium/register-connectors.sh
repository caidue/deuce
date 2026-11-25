#!/usr/bin/env bash
# Registers (or updates) every connector in this folder: <name>.json -> connector <name>.
# A connector fails until its service has run its Flyway migration (outbox table and publication),
# so this script restarts failed connectors until all of them run. Safe to run again at any time.
set -euo pipefail

CONNECT_URL="${CONNECT_URL:-http://localhost:8083}"
DIR="$(cd "$(dirname "$0")" && pwd)"

for config in "$DIR"/*.json; do
  name="$(basename "$config" .json)"
  echo "Registering $name"
  curl -fsS -X PUT -H "Content-Type: application/json" --data @"$config" \
    "$CONNECT_URL/connectors/$name/config" > /dev/null
done

while true; do
  pending=0
  for config in "$DIR"/*.json; do
    name="$(basename "$config" .json)"
    status="$(curl -fsS "$CONNECT_URL/connectors/$name/status" || true)"
    if ! grep -q '"tasks":\[{"id":0,"state":"RUNNING"' <<< "$status"; then
      pending=1
      echo "$name is not running yet (waiting for its service to create the outbox), restarting failed tasks"
      curl -fsS -X POST "$CONNECT_URL/connectors/$name/restart?includeTasks=true&onlyFailed=true" > /dev/null || true
    fi
  done
  [[ $pending -eq 0 ]] && break
  sleep 10
done
echo "All connectors are running"
