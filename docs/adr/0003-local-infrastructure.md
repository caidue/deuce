# 0003: Local infrastructure with Docker Compose and dev-mode servers

- Status: accepted
- Date: 2026-11-25

## Context

Development needs Kafka, Postgres, Redis, Kafka Connect with Debezium, Temporal, an observability stack and Toxiproxy. Hosting is not decided yet; Kubernetes comes in phase 6.

## Decision

- One `infra/compose/compose.yaml` runs everything locally.
- Kafka runs as a single KRaft node (no ZooKeeper).
- One Postgres instance holds one database per service (`booking`, `player`, `payment`, `lab`) with `wal_level=logical` for Debezium.
- Temporal runs as the CLI dev server (`temporal server start-dev`, in-memory, UI included) instead of the full server with its own database.
- Observability uses the `grafana/otel-lgtm` all-in-one image.
- All images are pinned to exact versions.

## Consequences

- The whole stack starts with one command and uses about 4 GB of RAM.
- Temporal workflow history is lost on restart. Acceptable for development; phase 6 replaces it with a persistent Temporal setup.
- One Postgres instance means database-per-service is a logical boundary only (separate databases, no cross-database queries).
- Single-node Kafka cannot show replication or broker failover. Fault injection focuses on services and the network instead.
