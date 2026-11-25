---
type: Pattern
title: Transactional outbox and inbox
description: How events leave a service exactly when its transaction commits, and how consumers process each event once.
tags: [architecture, outbox, inbox, debezium, kafka, idempotency]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T21:15:00Z"
---

# Problem

A use case changes its data and must tell others about it. Writing to Postgres and then to Kafka (a dual write) loses the event if the process dies in between, or publishes an event for a change that was rolled back. And every relay delivers at least once, so consumers see duplicates. Decision: ADR 0009 (`docs/adr/0009-transactional-outbox-and-inbox.md`).

# Flow

1. **Use case** (`HoldCourtUseCase`): saves the aggregate and calls the `BookingEventPublisher` port with the aggregate's recorded domain events.
2. **Outbound messaging adapter** (`OutboxBookingEventPublisher`): maps each domain event to its generated contract class (`BookingHeldV1`), fires a `debezium-quarkus-outbox` `ExportedEvent`. The extension inserts an `outbox_event` row in the same transaction and deletes it again.
3. **[Debezium](../technology/debezium.md)** reads the insert from the WAL and the Outbox Event Router writes it to `booking.events`: key = booking id, headers `id`, `eventType` (`BookingHeld.v1`), `traceparent`.
4. **Inbound messaging adapter** (`BookingEventsConsumer`): one `@Transactional @Incoming` method; skips event types it does not handle; `if (inbox.firstDelivery(id, "notification.court-held")) useCase.handle(command);`
5. **`libs/inbox`**: `INSERT … ON CONFLICT DO NOTHING` into `processed_message (consumer, message_id)` in the consumer's database. Rolls back with the work if the use case fails, so the redelivery is processed again.

# Guarantees (measured by `OutboxRelayTest`)

| Situation | Kafka | Consumer |
|---|---|---|
| Normal operation | each event once | once |
| Kafka Connect stopped cleanly, bookings made meanwhile | delivered after restart, each once | once |
| Kafka Connect killed | nothing lost; events since the last offset commit arrive again, same `id` | once (inbox drops the copy) |
| Kafka topics lost | the replication slot still holds unconfirmed WAL; Debezium resends from there | once |

Exactly-once processing = at-least-once delivery + idempotent consumer.

# Adding an outbox to a service

Migration with `outbox_event` (columns as in `booking-service` V1 and V2), `CREATE PUBLICATION <service>_outbox FOR TABLE outbox_event` and a guarded `GRANT SELECT … TO debezium`; `GRANT CONNECT ON DATABASE <service> TO debezium` in `infra/compose/postgres/init/01-databases.sql`; a connector file `infra/compose/debezium/<service>-outbox.json`; the contract schemas in `contracts/events/<service>/`.

Related: [service boundaries](service-boundaries.md) (contracts), [hexagonal architecture](hexagonal-architecture.md), [Kafka](../technology/kafka.md).
