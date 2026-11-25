---
type: Technology
title: Postgres
description: PostgreSQL holds one database per stateful service and enables logical replication for Debezium.
tags: [technology, postgres, database]
status: stable
resource: ../../infra/compose/compose.yaml
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T15:30:00Z"
---

# Setup

One instance, user `deuce` (local development only), port 5432. Databases `booking`, `player`, `payment`, `lab` are created by `infra/compose/postgres/init/01-databases.sql`. Started with `wal_level=logical` so [Debezium](debezium.md) can read the write-ahead log.

# Rules

- A service only connects to its own database. No cross-database queries.
- Schema migrations with Flyway, inside each service (from phase 1).
- Outbox tables live in the same database as the business tables, so both are written in one transaction.
