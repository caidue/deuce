---
type: Pattern
title: Transactional outbox and inbox
description: How events leave a service exactly when its transaction commits, and how consumers process each event once.
tags: [architecture, outbox, inbox, debezium, kafka, idempotency]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T18:00:00Z"
---

# Problem

A use case changes its data and must tell others about it. Writing to Postgres and then to Kafka (a dual write) loses the event if the process dies in between, or publishes an event for a change that was rolled back. And every relay delivers at least once, so consumers see duplicates. Decision: ADR 0009 (`docs/adr/0009-transactional-outbox-and-inbox.md`).

# Flow

1. **Use case** (`HoldCourtUseCase`): saves the aggregate and calls the `BookingEventPublisher` port with the aggregate's recorded domain events.
2. **Outbound messaging adapter** (`OutboxBookingEventPublisher`): maps each domain event to its generated contract class (`BookingHeldV1`), fires a `debezium-quarkus-outbox` `ExportedEvent`. The extension inserts an `outbox_event` row in the same transaction and deletes it again.
3. **[Debezium](../technology/debezium.md)** reads the insert from the WAL and the Outbox Event Router writes it to `booking.events`: key = booking id, headers `id`, `eventType` (`BookingHeld.v1`) and `traceparent` (from Debezium's own span `db-log-write`, ADR 0009). Kafka Connect runs with exactly-once source support: records and source offsets go into Kafka in one transaction.
4. **Inbound messaging adapter** (`BookingEventsConsumer`): reads with `isolation.level=read_committed`; one `@Transactional @Incoming` method; skips event types it does not handle; `if (inbox.firstDelivery(id, "notification.court-held")) useCase.handle(command);`
5. **`libs/inbox`**: `INSERT … ON CONFLICT DO NOTHING` into `processed_message (consumer, message_id)` in the consumer's database. Rolls back with the work if the use case fails, so the redelivery is processed again.

# Guarantees (measured by `OutboxRelayTest`)

| Situation | Kafka | Consumer |
|---|---|---|
| Normal operation | each event once | once |
| Kafka Connect stopped cleanly, bookings made meanwhile | delivered after restart, each once | once |
| Kafka Connect killed (`docker kill`) | nothing lost, each once: the open transaction is aborted, committed records and offsets match | once |
| Kafka Connect killed, exactly-once off | nothing lost; events since the last offset commit arrive again, same `id` (measured: 2 of 4 twice) | once (inbox drops the copy) |
| Kafka topics lost | the replication slot still holds unconfirmed WAL; Debezium resends from there | once (inbox) |

Two layers on purpose. Exactly-once source (KIP-618) removes the relay's duplicates, but a consumer can still crash after its database commit and before its Kafka offset commit, and Debezium's own docs say edge cases may remain. The inbox makes processing exactly once in every case: exactly-once processing = at-least-once delivery + idempotent consumer.

# Adding an outbox to a service

Migration with `outbox_event` (columns as in `booking-service` V1 and V2), `CREATE PUBLICATION <service>_outbox FOR TABLE outbox_event` and a guarded `GRANT SELECT … TO debezium`; `GRANT CONNECT ON DATABASE <service> TO debezium` in `infra/compose/postgres/init/01-databases.sql`; a connector file `infra/compose/debezium/<service>-outbox.json` (with `exactly.once.support=required`, so it refuses to run on a worker without it); consumers set `isolation.level=read_committed`; the contract schemas in `contracts/events/<service>/`.

Related: [service boundaries](service-boundaries.md) (contracts), [hexagonal architecture](hexagonal-architecture.md), [Kafka](../technology/kafka.md).
