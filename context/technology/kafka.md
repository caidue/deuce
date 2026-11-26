---
type: Technology
title: Kafka
description: Apache Kafka is the event backbone for asynchronous saga variants, domain events and fan-out.
tags: [technology, kafka, messaging]
status: stable
resource: ../../infra/compose/compose.yaml
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T21:30:00Z"
---

# Setup

Single broker in KRaft mode (no ZooKeeper). Inside compose: `kafka:9092`. From the host: `localhost:29092`. Kafka UI on port 8090. Data lives on the `kafka-data` volume (`KAFKA_LOG_DIRS`; the image default under `/tmp` lost all topics on restart). Topic auto-creation is off: topics are created by their owner's connector, or by `kafka-init` for `lab.saga-steps`.

# Use in Deuce

- Domain events published through the outbox via [Debezium](debezium.md). Topics are named `<owner>.events` (`booking.events`, `player.events`, `payment.events`, `weather.events`, `tournament.events`, `coaching.events`: 3 partitions, key = booking id, headers `id`, `eventType`, and `traceparent` from Debezium's tracing).
- Contracts: JSON Schemas in `contracts/events`, described in `contracts/asyncapi.yaml`.
- Commands and replies for async saga variants ([saga variants](../architecture/saga-variants.md)).
- Fan-out for rain cancellation (phase 5).
- `lab.saga-steps`: saga step telemetry, written directly (no outbox) by booking-, player- and payment-service through `libs/saga-telemetry`, read by lab-service ([saga telemetry](../architecture/saga-telemetry.md), ADR 0011).

# Rules

- Delivery is at least once. Every consumer is idempotent through `libs/inbox` (`processed_message` table, keyed by consumer and the `id` header).
- Consumers ignore event types and fields they do not know (tolerant reader).
- One channel and consumer group per handled event type (e.g. `player-service.reserve-quota` and `player-service.release-quota` both read `booking.events`).
- Producers never write to Kafka directly from business code; they insert into their outbox table.

# Limits

Single node: no replication or broker failover demos. See ADR 0003.
