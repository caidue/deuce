#!/usr/bin/env bash
# Local cluster (ADR 0024): creates the k3d cluster "deuce" if it is missing, imports every image the charts use
# from the local Docker daemon (nothing is pulled), and installs or upgrades both charts. Safe to run again.
# Needs the images first: ./mvnw package -DskipTests -Dquarkus.container-image.build=true (services) and
# cd frontend && npm run image (UI, ADR 0025).
set -euo pipefail

CLUSTER=deuce
NAMESPACE=deuce
DIR="$(cd "$(dirname "$0")" && pwd)"

if ! k3d cluster get "$CLUSTER" > /dev/null 2>&1; then
  # The gateway's Ingress is reached on host port 9080; metrics-server is not needed.
  k3d cluster create "$CLUSTER" --servers 1 --agents 0 -p "9080:80@loadbalancer" \
    --k3s-arg "--disable=metrics-server@server:0" --wait
fi

images="$( { helm template infra "$DIR/deuce-infra"; helm template app "$DIR/deuce"; } 2> /dev/null \
  | sed -nE 's/^ *image: "?([^" ]+)"?$/\1/p' | sort -u)"
missing=0
for image in $images; do
  if ! docker image inspect "$image" > /dev/null 2>&1; then
    echo "Missing locally: $image" >&2
    missing=1
  fi
done
[[ $missing -eq 0 ]] || { echo "Build or pull the missing images first" >&2; exit 1; }
# shellcheck disable=SC2086
k3d image import -c "$CLUSTER" $images

helm upgrade --install infra "$DIR/deuce-infra" -n "$NAMESPACE" --create-namespace --wait --timeout 5m
helm upgrade --install app "$DIR/deuce" -n "$NAMESPACE" --wait --timeout 5m
echo "Deuce is up: http://localhost:9080 (UI; the API paths go to the gateway)"
