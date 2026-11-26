---
type: Playbook
title: Local development
description: Steps to start the Deuce infrastructure, backend services and frontend on a developer machine.
tags: [operations, local, docker]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T17:00:00Z"
---

# Prerequisites

Docker with Compose v2, JDK 25 (for example Temurin 25; Maven itself is downloaded by `./mvnw`), Node 24 (`nvm use` in `frontend/`). About 4 GB of free RAM for the stack.

# Steps

1. Start infrastructure: `docker compose -f infra/compose/compose.yaml up -d`
2. Check health: `docker compose -f infra/compose/compose.yaml ps` (kafka, postgres, redis, connect report healthy). `connect-init` registers the Debezium connectors and keeps retrying until the services have created their outbox tables; `docker compose … logs connect-init` ends with "All connectors are running". `schema-registry-init` registers `contracts/` with the schema registry and ends with "All contracts are registered"; run it again after changing a contract (`docker compose -f infra/compose/compose.yaml run --rm schema-registry-init`, ADR 0016).
3. Build and test backend: `./mvnw verify` (needs Docker: Dev Services and Testcontainers start throwaway Postgres, Redis, Kafka and Kafka Connect)
4. Run a service in dev mode: `./mvnw -pl services/booking-service -am quarkus:dev`. Dev mode and the packaged jar (`java -jar services/<service>/target/quarkus-app/quarkus-run.jar`) use the compose stack with the service's own login; only tests use Dev Services.
5. Frontend: `cd frontend && nvm use && npm ci && npm start`, then open http://localhost:4200

# Database logins

Init scripts only run on an empty volume. To add the per-service logins to an existing instance, apply the idempotent script: `docker compose -f infra/compose/compose.yaml exec -T postgres psql -U deuce -d postgres < infra/compose/postgres/init/01-databases.sql`

# Sagas

Start booking, player, payment and saga-orchestrator (jars or dev mode), then `POST localhost:8101/doubles-bookings` with `X-Saga-Type: epic` or `anthology` (README has the commands). Make the provider decline a player with `PUT localhost:8103/psp/faults`. Seeded members (`ana` … `eli`) hold three open bookings each, `finn` is a guest, `gus` has no membership; register more with `PUT localhost:8102/players/{id}`. Workflows: Temporal UI on 8233. Tests: [testing](testing.md).

# Debezium

Connectors: `curl localhost:8083/connectors/booking-outbox/status`. After changing a connector file, run `CONNECT_URL=http://localhost:8083 infra/compose/debezium/register-connectors.sh` and restart the task if the status still shows old settings. Events: Kafka UI → topic `booking.events`.

# Reset

`docker compose -f infra/compose/compose.yaml down -v` removes containers and the Kafka and Postgres volumes.

Ports are listed in [ports](ports.md).
