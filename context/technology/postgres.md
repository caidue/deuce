---
type: Technology
title: Postgres
description: PostgreSQL holds one database per stateful service and enables logical replication for Debezium.
tags: [technology, postgres, database]
status: stable
resource: ../../infra/compose/compose.yaml
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T17:00:00Z"
---

# Setup

One instance, port 5432. `infra/compose/postgres/init/01-databases.sql` creates one database and one login per service: `booking`, `player`, `payment`, `notification` (inbox), `lab`, owned by `booking_app`, `player_app`, … (password = login name, local development only). A login can connect only to its own database. The admin user is `deuce`. The schema registry has its own login and database, `schema_registry` (ADR 0016). Started with `wal_level=logical` so [Debezium](debezium.md) can read the write-ahead log.

# Rules

- A service only connects to its own database, with its own login. Postgres rejects anything else (`permission denied for database`).
- Schema migrations with Flyway, inside each service (`src/main/resources/db/migration`, run at start). Hibernate only validates the schema. `libs/inbox` ships its table as a repeatable migration in `db/inbox`.
- Login `debezium` (replication) may connect to `booking`, `player` and `payment` and read only `outbox_event`. Each outbox database has a publication `<service>_outbox` and a replication slot.
- Outbox tables live in the same database as the business tables, so both are written in one transaction.
