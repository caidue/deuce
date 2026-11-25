---
type: Playbook
title: Local development
description: Steps to start the Deuce infrastructure, backend services and frontend on a developer machine.
tags: [operations, local, docker]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T15:30:00Z"
---

# Prerequisites

Docker with Compose v2, a JDK to run Gradle (Java 25 is downloaded automatically through the toolchain), Node 24 (`nvm use` in `frontend/`). About 4 GB of free RAM for the stack.

# Steps

1. Start infrastructure: `docker compose -f infra/compose/compose.yaml up -d`
2. Check health: `docker compose -f infra/compose/compose.yaml ps` (kafka, postgres, redis, connect report healthy)
3. Build and test backend: `./gradlew build`
4. Run a service: `./gradlew :services:booking-service:bootRun`
5. Frontend: `cd frontend && nvm use && npm ci && npm start`, then open http://localhost:4200

# Reset

`docker compose -f infra/compose/compose.yaml down -v` removes containers and the Kafka and Postgres volumes.

Ports are listed in [ports](ports.md).
