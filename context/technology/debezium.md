---
type: Technology
title: Debezium
description: Debezium on Kafka Connect reads outbox tables from Postgres and publishes their rows as Kafka events.
tags: [technology, debezium, outbox, cdc]
status: stable
resource: http://localhost:8083
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T17:15:00Z"
---

# Why

The transactional outbox pattern: a service writes its business change and an outbox row in one database transaction. Debezium reads committed outbox rows from the [Postgres](postgres.md) write-ahead log (change data capture) and publishes them to [Kafka](kafka.md). No event is lost and none is published for a rolled-back transaction.

# Setup

Kafka Connect with Debezium 3.7 at `http://localhost:8083`. Uses the Outbox Event Router transform. Connectors are registered per service in phase 1.

# Alternatives considered

Publishing from the service process (for example a polling publisher). Debezium was chosen to learn CDC and keep publishing outside the service process.

# Write side in the services

Services insert outbox rows with Debezium's Quarkus outbox extension (`io.debezium:debezium-quarkus-outbox` 3.7.1): the persistence adapter fires an exported event and the extension writes the row in the same transaction as the aggregate (ADR 0005).
