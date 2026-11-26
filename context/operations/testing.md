---
type: Playbook
title: Testing
description: The test layers of Deuce, what each one proves, and how to run them.
tags: [operations, testing, testcontainers, pact, archunit]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T21:00:00Z"
---

# Layers

| Layer | Where | What it proves | Needs |
|---|---|---|---|
| Domain unit tests | `*/domain/*Test`, `EpicSagaTest` | Rules and saga logic in plain Java, with fakes | nothing |
| Architecture | `ArchitectureTest` per module, `libs/test-support` | Hexagon, CQRS, one use case per endpoint, service boundaries | nothing |
| Service tests | `@QuarkusTest` per service | REST and Kafka adapters against real Postgres, Redis, Kafka (Dev Services) or Temporal (Dev Services) | Docker |
| Outbox relay | `OutboxRelayTest` (booking) | Debezium delivers every event exactly once through restarts and crashes (ADR 0009) | Docker |
| Contracts | `*PactTest` (consumers), `*PactVerificationTest` (providers) | Providers do what consumers rely on (status codes, problem types, message fields). Every contract has one (ADR 0015): HTTP between all services, every Kafka consumer (providers `<service>-events`, `saga-orchestrator-commands`), and the telemetry stream (`saga-telemetry`) | Docker |
| Schema compatibility | `SchemaRegistrySystemTest` (system-tests), CI job `contracts` | The registry script registers every contract; adding fields passes, retyping or removing one fails, a `.v2.json` file may break (ADR 0016). CI replays the base commit's contracts first | Docker |
| System | `system-tests` (`DoublesSagaSystemTest`, `LabRunSystemTest`, `RainSystemTest`, `RushHourSystemTest`, `TournamentSystemTest`, `LessonSystemTest`) | Every saga variant keeps the invariants against the real services (ADR 0010); a lab run records the whole saga from telemetry (ADR 0011); 40 groups at once through the gateway get exactly one court each or 409, and a player who keeps clicking gets 429; the lab's `RUSH_HOUR` run checks the same through the gateway for Epic and Anthology (ADR 0014); 20 entries at once rank a draw by rating (ADR 0017); a lesson's charge equals its payouts, a decline frees court and coach, and an unreachable coach is paid once reachable (ADR 0018); the lab plays both lesson scenarios and the tournament run against the real services (ADR 0019). One shared landscape | Docker, built services |
| Load | `load/` (`DoublesBookingSimulation`, Gatling) | One saga variant at a steady rate, end to end; writes `target/load-results/<saga>.json` | The running stack |
| Lab | `LabRunTest` (lab-service) | Runs, recordings and the SSE stream, with `FakeClub` reporting real steps through Kafka | Docker |

# Commands

- Everything: `./mvnw verify` (about 5 minutes).
- Skip the full-landscape suite: `./mvnw verify -DskipSystemTests`.
- One module: `./mvnw -pl services/payment-service -am verify`.
- Only the system tests (services already packaged): `./mvnw -pl system-tests verify`.

# Conventions

- Tests share one database per module, so each test uses fresh ids, players (`PUT /players/{id}`) and future days (`TestSlots`).
- Kafka consumer tests send messages shaped like the outbox router's (headers `id`, `eventType`) and wait with a marker message on a one-partition topic.
- Outbox contract tests keep outbox rows (`quarkus.debezium-outbox.remove-after-insert=false`) and validate payloads against `contracts/events`.
- Pact files are committed in `contracts/pacts`; consumers regenerate them with fixed example values; CI fails if the build changed them.
- Choreography is eventually consistent: system tests wait for the invariants and log how long the services disagreed.
