---
type: Technology
title: Kafka
description: Apache Kafka is the event backbone for asynchronous saga variants, domain events and fan-out.
tags: [technology, kafka, messaging]
status: stable
resource: ../../infra/compose/compose.yaml
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T15:30:00Z"
---

# Setup

Single broker in KRaft mode (no ZooKeeper). Inside compose: `kafka:9092`. From the host: `localhost:29092`. Kafka UI on port 8090.

# Use in Deuce

- Domain events (booking, payment, player) published through the outbox via [Debezium](debezium.md).
- Commands and replies for async saga variants ([saga variants](../architecture/saga-variants.md)).
- Fan-out for rain cancellation (phase 5).
- `lab.saga-steps` telemetry topic for the UI (phase 3).

# Rules

- Delivery is at least once. Every consumer is idempotent (processed-message table with a unique constraint).
- Producers never write to Kafka directly from business code; they insert into their outbox table.

# Limits

Single node: no replication or broker failover demos. See ADR 0003.
