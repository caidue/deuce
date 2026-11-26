# 0015: Pact for every contract

- Status: accepted
- Date: 2026-11-27

## Context

Pact (ADR 0008) pinned some contracts as they were built:

- the lab's HTTP calls;
- the call chain;
- orchestrator → payment-service;
- four saga messages.

Most Kafka consumers had none: notification, the Anthology choreography, the rain fan-out, the orchestrator's other commands and its forwarded answers, and the telemetry stream. Neither had orchestrator → booking-service, orchestrator → player-service, or booking-service → orchestrator.

A schema change that a consumer still relied on would only have shown up in the system tests, or not at all. Pact names a file after consumer and provider, so a pair that has both an HTTP and a message contract (payment-service calls booking-service and reads its events) would overwrite one file with the other.

## Options

1. **One provider name per service.** Mixing HTTP and message interactions in one file needs Pact V4 and per-interaction filtering in every provider test.
2. **Separate provider names for messages.** `<service>-events` for a service's topic, `saga-orchestrator-commands` for the commands, `saga-telemetry` for the step library. HTTP keeps the plain service name.

## Decision

Option 2. Every consumer of every contract has a pact:

| Provider | Consumers |
|---|---|
| `booking-service-events` | notification (held, cancelled, rained out, moved, doubles cancelled); player and payment (Anthology request and failure, rain cancellation); saga-orchestrator (Fantasy Fiction confirmation and failure) |
| `player-service-events` | payment (QuotaReserved); booking (QuotaRejected); saga-orchestrator (both, Fantasy Fiction) |
| `payment-service-events` | booking and saga-orchestrator (PaymentsCompleted, PaymentsFailed) |
| `weather-service-events` | booking (RainStarted) |
| `saga-orchestrator-commands` | player (ReserveQuota, ReleaseQuota), payment (ChargeShares, RefundBooking), booking (ConfirmBooking, FailBooking) |
| `saga-telemetry` | lab-service (a saga step) |
| `booking-service` (HTTP) | lab-service, payment-service (chain), saga-orchestrator (hold, confirm, fail) |
| `player-service` (HTTP) | lab-service, booking-service (chain), saga-orchestrator (reserve, release) |
| `payment-service` (HTTP) | lab-service, player-service (chain), saga-orchestrator |
| `saga-orchestrator` (HTTP) | booking-service (Epic, Fairy Tale, Parallel) |
| `weather-service` (HTTP) | lab-service |

Rules:

- **Consumer side.** A consumer test feeds the pact's message through the real Kafka consumer method, inbox and use case included, and checks the effect through the service's API (or, for saga-orchestrator, the answer it forwards). It lists only the fields that consumer reads.
- **Provider side.** A provider test produces each message with the real outbox mapping (`toOutboxEvent`), exactly as Debezium publishes it.
- **Not pinned:**
  - Fantasy Fiction's 504 (it would need the orchestrator's full 20 s wait).
  - The lab's calls through the gateway: they are booking-service's own contract passed through, already pinned for lab-service.

## Consequences

- A field a consumer reads cannot disappear or change type without a provider build failing.
- Provider states must be repeatable, because several consumers can share one. A state that holds a slot uses a fixed booking id, since the hold is idempotent per id.
- Consumer tests run the real use cases, so they need the service's Dev Services (Postgres, Kafka, Redis), like the other Quarkus tests.
- Pact checks what consumers use. It does not check compatibility between schema versions; that is a registry's job (PLAN phase 5).
