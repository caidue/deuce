# Directory Update Log

## 2026-11-27

**Replaced** the visual metaphor with the system map (ADR 0026).

## 2026-11-26

**Updated** service landscape: coaching-service's outbox (ADR 0020).

**Updated** saga telemetry (`SagaStep.v2`, lesson steps) and visual metaphor (lessons, entry board), ADR 0019.

**Updated** service landscape: tournament-service and coaching-service, ratings and payouts (ADRs 0017, 0018).

**Updated** service boundaries: Pact for every contract, message provider names (ADR 0015).

**Updated** visual metaphor: the club gate shows the gateway's answers in a rush (`RUSH_HOUR`, ADR 0014).

**Updated** service landscape: the gateway routes and rate-limits (ADR 0014).

**Updated** saga telemetry (booking-service's rain steps) and visual metaphor (rain over the club): the lab's `RAIN` scenario.

**Updated** service landscape: notification-service also tells players about cancellations and rain.

**Updated** service landscape: weather-service (rain, ADR 0013).

**Updated** saga variants: Fairy Tale and Horror Story (ADR 0012), first measurements.

**Updated** service boundaries: lab-service's pacts with booking, player and payment.

**Updated** service landscape, visual metaphor: network faults through Toxiproxy (orchestrator to payment).

**Updated** outbox and inbox: traceparent comes from Debezium's tracing.

**Updated** visual metaphor: the scene follows real saga steps.

**Updated** service landscape and saga telemetry: lab-service runs scenarios, records steps and streams them (SSE).

**Added** saga telemetry (ADR 0011): participants report steps through `libs/saga-telemetry`.

**Updated** outbox and inbox: Kafka Connect runs with exactly-once source support; measured, a crash no longer redelivers. The inbox stays for consumer-side redeliveries.

**Updated** saga variants (Epic and Anthology implemented, ADR 0010), service boundaries (OpenAPI, Pact), service landscape, architecture rules (patterns the rules lead to).

## 2026-11-25

**Added** outbox and inbox (ADR 0009). **Updated** service landscape (booking and notification implemented), service boundaries (contracts and inbox exist).

**Enforced** service boundaries: Maven allowlist and libs parent, `BoundaryRules` (service and library), contract and interface-endpoint rules, per-service Postgres logins. **Updated** architecture rules, service boundaries (now stable), service landscape.

**Added** service boundaries (ADR 0008): no shared kernel or shared service, allowlisted technical libraries incl. `libs/inbox`, contract-first schemas with per-service generated classes, Pact. **Updated** service landscape.

**Updated** service landscape for Quarkus 3.33 LTS.

**Added** hexagonal architecture and CQRS. **Rewrote** architecture rules for the hexagon, one use case per endpoint and CQRS (ArchUnit + Maven Enforcer). **Updated** service landscape for Quarkus.

**Created** service landscape, saga variants, architecture rules and visual metaphor. Services exist as skeletons only.
