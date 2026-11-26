# Deuce

**Distributed sagas on a pixel-art tennis court.**

Deuce is a tennis and padel club booking platform, built to learn and show how distributed transactions behave in practice. One booking flow, the doubles split payment, is implemented as all **8 saga variants** from *Software Architecture: The Hard Parts* and runs on real Kafka, Redis, Postgres and Temporal. A Game Boy Color–style UI shows what actually happens, including the failures.

![Phase 0 club scene](docs/images/phase0-club.png)

> Status: **Phase 2** (first two sagas). Four players can book a court together and split the price, as an **Epic** saga (REST, orchestrated by Temporal) or an **Anthology** saga (Kafka choreography), chosen per request. One failure suite (declined payments, rejected quota, a hold that runs out while charging) runs against both and checks that no hold, charge or quota is left behind. Phase 3 has started: the lab plays scenarios against the real services, records each saga from the steps the participants report, and the UI follows it live or replays a recorded run (`frontend/public/replays`).

| Anthology, a payment is declined: every undo step, in the order it happened | Epic, the link to the bank is cut: the umpire waits at the fence |
|---|---|
| ![Anthology run in the lab UI](docs/screenshots/lab-anthology-payment-declined.png) | ![Epic run with a cut network link](docs/screenshots/lab-epic-bank-cut-off.png) |

Screenshots of live runs against the compose stack (placeholder CC0 art).

## Stack

| Area | Technology |
|---|---|
| Backend | Java 25, Quarkus 3.33 LTS, Maven; hexagonal services, one use case per endpoint, CQRS on one database, contract-first APIs and events |
| Messaging | Apache Kafka 4 (KRaft), Debezium outbox (CDC) |
| Sagas | Temporal (orchestrated), Kafka choreography |
| Data | PostgreSQL 18 (database per service), Redis 8 |
| Observability | OpenTelemetry, Grafana, Tempo, Loki, Prometheus |
| Fault injection | Toxiproxy |
| Contracts | JSON Schema + AsyncAPI (events), OpenAPI (HTTP) with generated clients and server interfaces, Pact |
| Testing | JUnit 6, Quarkus Dev Services, Testcontainers (Debezium restarts and crashes, full-landscape saga suite), ArchUnit fitness functions |
| Frontend | Angular 22, Phaser 4, CC0 placeholder pixel art |

## Quick start

```bash
docker compose -f infra/compose/compose.yaml up -d
./mvnw verify          # needs JDK 25 and Docker
cd frontend && npm ci && npm start
```

Try the booking flow against the compose stack:

```bash
./mvnw -q -pl services/booking-service,services/notification-service -am package -DskipTests
java -jar services/booking-service/target/quarkus-app/quarkus-run.jar &
java -jar services/notification-service/target/quarkus-app/quarkus-run.jar &
# startsAt: any future full hour within opening hours (07:00–22:00 Berlin time)
curl -X POST localhost:8101/bookings -H 'Content-Type: application/json' \
  -d '{"courtId":"clay-1","startsAt":"2026-12-01T09:00:00Z","playerId":"ana"}'
curl 'localhost:8105/notifications?playerId=ana'
```

The event shows up in Kafka UI (topic `booking.events`) and the whole trace in Grafana (Explore → Tempo).

Then open http://localhost:4200. Infrastructure UIs: Kafka UI http://localhost:8090, Temporal http://localhost:8233, Grafana http://localhost:3000.

## Documentation

- [Project plan](docs/PLAN.md): goals, stack, the 8 sagas, phases
- [Visual design](docs/VISUAL_DESIGN.md): how the pixel town maps to the architecture
- [Architecture decisions](docs/adr/), e.g. [0009 outbox and inbox](docs/adr/0009-transactional-outbox-and-inbox.md), [0010 Epic and Anthology](docs/adr/0010-first-two-sagas-epic-and-anthology.md)
- [Knowledge base](context/index.md) in [Open Knowledge Format](https://github.com/open-knowledge-format/open-knowledge-format)
