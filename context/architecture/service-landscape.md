---
type: Architecture Overview
title: Service landscape
description: The Deuce services, what each owns, and how they communicate.
tags: [architecture, services]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T21:30:00Z"
---

# Services

| Service | Port | Owns | Status |
|---|---|---|---|
| gateway | 8080 | Routing of the public paths (Vert.x HTTP Proxy), a token bucket per player for booking attempts in Redis (Bucket4j), 429 with Retry-After (ADR 0014) | routes and limits |
| booking-service | 8101 | Courts, slots, bookings; saga entry point | single and doubles bookings, saga switch, participant API; outbox to `booking.events` |
| player-service | 8102 | Players, memberships, quotas, ratings | quota reservations (REST and Anthology events), ratings (`GET /players/{id}`) |
| payment-service | 8103 | Simulated PSP: charges, split payments, refunds, payouts | charges, refunds and payouts with idempotency keys, fault flags, Anthology payment intents |
| saga-orchestrator | 8104 | Temporal workers for orchestrated sagas | Epic saga on Temporal |
| notification-service | 8105 | Simulated notifications (Kafka consumer) | notifies held courts, cancellations and rain (one consumer group per event type) through the inbox |
| weather-service | 8106 | Simulated weather: rain spells, published as RainStarted | rain API, outbox to `weather.events` (ADR 0013) |
| lab-service | 8107 | Scenarios, fault controls, telemetry, run recording, SSE to the UI | runs, steps, invariants, metrics, SSE, PSP and network faults (ADR 0011) |
| tournament-service | 8108 | Tournaments and their entry lists | entries ranked by rating under a row lock, draw and waitlist from a Redis sorted set, outbox to `tournament.events` (ADR 0017) |
| coaching-service | 8109 | Coaches and lessons | the lesson saga on Temporal (task queue `lessons`): court, charge as pivot, payouts to coach and club (ADR 0018); outbox to `coaching.events` (ADR 0020) |

All services are [Quarkus](../technology/quarkus.md) 3.33 LTS on Java 25 with a health endpoint at `/q/health`. Inside, each service is a [hexagon with one use case per endpoint](hexagonal-architecture.md) and uses [CQRS on its own database](cqrs.md).

# Communication

- Synchronous: REST between services.
- Asynchronous: [Kafka](../technology/kafka.md), with events published through the [transactional outbox](outbox-and-inbox.md) ([Debezium](../technology/debezium.md)) and consumed through the inbox.
- Orchestration: [Temporal](../technology/temporal.md) workflows in saga-orchestrator (doubles) and coaching-service (lessons).
- Contracts are schema files in `contracts/`, and each service generates its own classes from them. See [service boundaries](service-boundaries.md).
- Services never share domain code or databases. See [architecture rules](architecture-rules.md) and ADR 0002 (`docs/adr/0002-monorepo-and-service-isolation.md`).

# Data

Each stateful service has its own database and login in one [Postgres](../technology/postgres.md) instance: `booking`, `player`, `payment`, `notification`, `lab`, `weather`, `tournament`, `coaching`.

Service boundaries will be justified in a dedicated ADR using the book's granularity disintegrators and integrators (phase 1).
