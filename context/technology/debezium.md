---
type: Technology
title: Debezium
description: Debezium on Kafka Connect reads outbox tables from Postgres and publishes their rows as Kafka events.
tags: [technology, debezium, outbox, cdc]
status: stable
resource: http://localhost:8083
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T18:00:00Z"
---

# Why

The transactional outbox pattern: a service writes its business change and an outbox row in one database transaction. Debezium reads committed outbox rows from the [Postgres](postgres.md) write-ahead log (change data capture) and publishes them to [Kafka](kafka.md). No event is lost and none is published for a rolled-back transaction.

# Setup

Kafka Connect with Debezium 3.7 at `http://localhost:8083`. One Postgres connector per service with an outbox, defined in `infra/compose/debezium/<service>-outbox.json` (`booking-outbox`, `player-outbox`, `payment-outbox`). The `connect-init` compose service registers them and restarts them until each service has created its outbox table and publication; `infra/compose/debezium/register-connectors.sh` does the same from the host (`CONNECT_URL=http://localhost:8083`).

Connector settings that matter: `pgoutput`, publication `booking_outbox` over `outbox_event` only (created by Flyway, `publication.autocreate.mode=disabled`), replication slot `booking_outbox`, `snapshot.mode=no_data`, string converters, `extended.headers.enabled=false`, Outbox Event Router (topic `${routedByValue}.events`, key `aggregateid`, header `eventType` from the `type` column; tracing from `tracingspancontext`, which also sets the `traceparent` header). The connector creates its topic with 3 partitions. Login `debezium`: `REPLICATION`, may read `outbox_event` and nothing else.

Exactly-once source (KIP-618): the worker sets `CONNECT_EXACTLY_ONCE_SOURCE_SUPPORT=enabled`, each connector `exactly.once.support=required`, consumers `isolation.level=read_committed`. A multi-worker cluster must enable it in two rolling steps (`preparing`, then `enabled`); here there is one worker.

Guarantees and the restart/crash test: [outbox and inbox](../architecture/outbox-and-inbox.md), ADR 0009.

# Alternatives considered

Publishing from the service process (for example a polling publisher). Debezium was chosen to learn CDC and keep publishing outside the service process.

# Write side in the services

Services insert outbox rows with Debezium's Quarkus outbox extension (`io.debezium:debezium-quarkus-outbox` 3.7.1): the messaging adapter fires an `ExportedEvent` and the extension writes the row in the same transaction as the aggregate, then deletes it (ADR 0005, ADR 0009). Table `outbox_event` (`quarkus.debezium-outbox.table-name`), no extra columns; with OpenTelemetry on, the extension fills `tracingspancontext`.

# Pitfalls seen

- `timestamptz` columns reach the router as strings, so `table.field.event.timestamp` cannot point at `timestamp` (it wants epoch millis). The payload carries `occurredAt` instead.
- Changing a connector's config with a `PUT` did not always restart its task with the new settings; restart the task (or Connect) and check the result.
- Tracing: compose builds `deuce/connect:3.7.1-otel` (`infra/compose/connect/Dockerfile`) with the OpenTelemetry Java agent (pinned version and SHA-256), `ENABLE_OTEL=true`, and only the agent's API bridge enabled. Spans `db-log-write` and `debezium-read` per relayed event. The system tests use the plain image (tracing is off there).
