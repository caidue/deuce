# 0009: Transactional outbox, Debezium relay and inbox

- Status: accepted
- Date: 2026-11-25

## Context

A service must change its own data and publish an event about it. Writing to Postgres and Kafka in two steps loses or invents events whenever one of them fails (the dual-write problem). Sagas in later phases depend on events that are neither lost nor published for rolled-back changes. Kafka and every relay deliver at least once, so consumers also see some events twice.

## Options

1. Publish to Kafka from the use case, after the commit
2. Transactional outbox, relayed by a polling publisher inside the service
3. Transactional outbox, relayed by Debezium (change data capture on the write-ahead log)
4. Kafka transactions end to end (exactly-once from database to consumer)

## Decision

Option 3, with an inbox on the consumer side.

**Producer.** The use case stores the aggregate and calls a publisher port. The messaging adapter maps the domain event to its contract class (`contracts/events`) and fires a `debezium-quarkus-outbox` `ExportedEvent`; the extension inserts the row into `outbox_event` in the same transaction and deletes it right away (Debezium reads the insert from the WAL). Columns: `aggregatetype` (owner, e.g. `booking`), `aggregateid` (Kafka key, keeps one aggregate's events in order), `type` (`<Event>.v<n>`), `payload` (JSON), `tracingspancontext` (trace context, written by the extension).

**Relay.** One Debezium Postgres connector per service (`infra/compose/debezium/<service>-outbox.json`), registered by the `connect-init` compose service:

- `pgoutput`, a publication over the outbox table only (created by the service's Flyway migration) and its own replication slot. `snapshot.mode=no_data`: rows are deleted immediately, there is nothing to snapshot.
- Login `debezium` with `REPLICATION`, `CONNECT` on databases with an outbox, and `SELECT` on `outbox_event` only.
- Outbox Event Router: topic `<aggregatetype>.events`, key `aggregateid`, headers `id`, `eventType` and, from Debezium's tracing, `traceparent`; string converters, so the value is the payload JSON as written.
- The connector creates its topic (`topic.creation.default.*`, 3 partitions). The broker does not auto-create topics.

**Consumer.** Inbound messaging adapters ignore event types they do not handle and unknown fields (tolerant reader), and run the use case behind `libs/inbox` in one transaction, keyed by the `id` header.

**Delivery guarantees, measured** (`OutboxRelayTest`): every event reaches Kafka, also when Kafka Connect is down while bookings are made. After a clean restart each event arrives exactly once. After a crash (`docker kill`) events since Connect's last offset commit arrive again with the same `id`, which the inbox drops. Exactly-once processing = at-least-once delivery + idempotent consumer.

**Update 2026-11-26: exactly-once source.** Kafka Connect runs with `exactly.once.source.support=enabled` (KIP-618), every connector with `exactly.once.support=required`, and consumers read with `isolation.level=read_committed`. Connect then writes the records and its source offsets in one Kafka transaction. Measured with the same test: without it, the two bookings made around the crash arrived twice; with it, every event arrived once, also after the crash, and the test now asserts that. The inbox stays: it covers redeliveries on the consumer side (crash between the database commit and the offset commit), and Debezium documents that edge cases of the Kafka implementation may remain. This is not option 4: the producing service still writes no Kafka transaction itself.

## Consequences

- No dual writes: an event exists if and only if its transaction committed.
- Events arrive with a delay (the relay hop is about a second locally) and possibly twice. Consumers must be idempotent; `libs/inbox` makes that one line.
- Every service with an outbox needs a migration with the table and publication, a connector file and a `GRANT CONNECT` for `debezium`.
- A replication slot keeps WAL until Debezium confirms it. A connector that stays down fills the disk; alert on slot lag before deploying (phase 6).
- Traces run from the request through the relay to every consumer.

**Update 2026-11-26: Debezium's own tracing.** Phase 1 carried the trace in a hand-made `traceparent` column, so the relay had no span. Now Kafka Connect runs a small image (`infra/compose/connect/Dockerfile`) with the OpenTelemetry Java agent 2.34.0, downloaded from Maven Central at build time and checked against its published SHA-256. The outbox event router continues the trace from `tracingspancontext` (`tracing.with.context.field.only=true`): `db-log-write` under the service's `outbox-write`, then `debezium-read`, and it writes the `traceparent` header so every consumer span hangs under `db-log-write`. The agent's automatic instrumentation is off (`OTEL_INSTRUMENTATION_COMMON_DEFAULT_ENABLED=false`, only the API bridge on): its Kafka producer span had no parent and overwrote the header, so consumers started new traces, and its JDBC and internal-topic spans were noise. The `traceparent` column is dropped. A Connect without the agent still relays everything, but consumers then start new traces. One Anthology saga is now a single trace over six services.
- Option 4 is not used: Kafka transactions cannot include the Postgres write, so they do not solve the dual write.
