# Deuce

**Distributed sagas, made visible.**

Deuce is a tennis and padel club booking platform, built to learn and show how distributed transactions behave in practice. One booking flow, the doubles split payment, is implemented as all **8 saga variants** from *Software Architecture: The Hard Parts* and runs on real Kafka, Redis, Postgres and Temporal. The lab UI plays every step of a run on an isometric map of the system, including the failures: which service did what, over REST or through Kafka, what was undone, and whether the services agree afterwards.

![The Saga Lab: pick a scenario and a saga, then run it on the real services](docs/screenshots/lab-overview.webp)

> Status: **Phase 6** started (deployment: container images and a local Kubernetes cluster with the UI done). Phase 5 (rain, rush hour, tournaments, coach lessons) is complete. Four players book a court together and split the price; `X-Saga-Type` picks one of the eight saga variants from *Software Architecture: The Hard Parts*. One failure suite (declined payments, rejected quota, a hold that runs out while charging) runs against all eight and checks that no hold, charge or quota is left behind. The lab plays scenarios against the real services and records each saga from the steps the participants report; the UI follows it live or replays a recorded run (`frontend/public/replays`). The UI picks the variant with three switches (or on the saga cube), explains every step as it plays, and compares all eight from the lab's runs (ADR 0026). Load benchmarks (Gatling) for all eight are below, including a rush hour of 200 players through the gateway.

| Epic, a payment is declined: the orchestrator calls each service and gets a refusal from payment-service | Anthology, the same scenario: no orchestrator, every step is an event through Kafka, then the undo steps |
|---|---|
| ![Epic run in the lab: Carla's card is declined](docs/screenshots/lab-epic-payment-declined.webp) | ![Anthology run in the lab: events through Kafka and the compensations](docs/screenshots/lab-anthology-payment-declined.webp) |

Screenshots of live runs against the local cluster (`http://localhost:9080`). The switch in the top bar flips to the dark theme (ADR 0027):

![Rain after booking in the dark theme: weather-service's event puts the match on the indoor waitlist](docs/screenshots/lab-dark-mode.webp)

## The eight sagas, measured

Each saga variant played every lab scenario three times against the compose stack on one machine (median shown). Latency runs from the booking request to booking-service's final step; the window is how long the services still disagreed after the booking showed its outcome (ADR 0011).

| Saga | Comm. | Cons. | Coord. | Everyone pays | Payment declined (window) | Slow payments | Bank cut off 4 s |
|---|---|---|---|---|---|---|---|
| Epic | sync | atomic | orch. | 118 ms | 140 ms (0 ms) | 6.1 s, CONFIRMED | 7.1 s |
| Phone Tag | sync | atomic | choreo. | 56 ms | 64 ms (0 ms) | 6.1 s, CONFIRMED | 74 ms |
| Fairy Tale | sync | eventual | orch. | 115 ms | 127 ms (0 ms) | 6.1 s, CONFIRMED | 7.1 s |
| Time Travel | sync | eventual | choreo. | 55 ms | 71 ms (0 ms) | 6.1 s, CONFIRMED | 47 ms |
| Fantasy Fiction | async | atomic | orch. | 1.4 s | 1.7 s (0 ms) | 7.3 s, CONFIRMED | 1.1 s |
| Horror Story | async | atomic | choreo. | 1.5 s | 1.7 s (530 ms) | 5.1 s, FAILED (TIMED_OUT), answer broken 3/3 | 1.9 s |
| Parallel | async | eventual | orch. | 889 ms | 802 ms (0 ms) | 6.8 s, CONFIRMED | 511 ms |
| Anthology | async | eventual | choreo. | 1.5 s | 1.8 s (578 ms) | 7.5 s, CONFIRMED | 1.5 s |

What the numbers show:

- **Sync is fast, async pays for the relay.** The REST variants finish in 50 to 150 ms; every Kafka hop goes through the outbox and Debezium, so the async variants need 1 to 2 s.
- **Choreography without a coordinator has an inconsistency window.** Anthology and Horror Story show FAILED about half a second before the refunds and the quota release are done. The orchestrated variants compensate first and fail the booking last (window 0).
- **Parallel is the fastest async variant**: it charges while the quota is checked. The price: a refused player costs four charges and four refunds (see the failure suite).
- **Only the variants that call the bank over REST notice a cut link.** Epic and Fairy Tale wait 7 s (Temporal retries the charge); everything else does not use that link.
- **Horror Story breaks.** With slow payments (1.5 s per charge) it gives up after its 5 s wait and answers FAILED, then the bank still charges two players and refunds all four 1.5 s later: the client's answer was false (3 of 3 runs). The invariants hold only because every compensation is idempotent.

![The comparison view: the eight sagas from every finished lab run](docs/screenshots/compare-eight-sagas.webp)

*The comparison view in the lab, from every finished run (here *Payment declined* on the local cluster): median latency, how long readers could see the services disagree, compensations, outcomes. Horror Story and Anthology are the two with an inconsistency window.*

Details per variant: [ADR 0012](docs/adr/0012-the-remaining-six-sagas.md) and [saga variants](context/architecture/saga-variants.md). 
### Under load

The Gatling simulation in `load/` books doubles at a steady rate with one variant, every booking with four fresh members and its own slot, and measures each booking from the request until its saga ended (polling the eventual variants). Same machine, compose stack, all payments go through:

| Saga | 4/s for 30 s: p50 / p95 (confirmed) | 10/s for 20 s: p50 / p95 (confirmed) |
|---|---|---|
| Epic | 408 ms / 414 ms (120/120) | 406 ms / 410 ms (200/200) |
| Phone Tag | 56 ms / 69 ms (120/120) | 44 ms / 59 ms (200/200) |
| Fairy Tale | 417 ms / 425 ms (120/120) | 413 ms / 421 ms (200/200) |
| Time Travel | 108 ms / 112 ms (120/120) | 106 ms / 108 ms (200/200) |
| Fantasy Fiction | 2.0 s / 2.3 s (120/120) | 2.2 s / 2.5 s (200/200) |
| Horror Story | 1.7 s / 2.1 s (120/120) | 1.8 s / 2.0 s (200/200) |
| Parallel | 817 ms / 1.0 s (120/120) | 919 ms / 1.2 s (200/200) |
| Anthology | 1.9 s / 2.1 s (120/120) | 1.4 s / 1.9 s (200/200) |

- Every booking confirmed at both rates: on this machine the system is not saturated at 10 bookings per second, so these are the variants' own costs, not queueing. The sync variants stay in the tens or hundreds of milliseconds; every async variant pays about 2 s of relay through outbox, Debezium and Kafka.
- Epic and Fairy Tale take about 400 ms under load against about 120 ms for a single booking: Temporal's workflow and activity round trips. The eventual variants also include the 100 ms polling interval of the simulation.
- Load alone did not break Horror Story here (its 5 s wait was never reached). It breaks on slow participants, as the lab shows above.

Run it yourself: `./mvnw -pl load gatling:test -Dsaga=parallel -Drate=10 -Dseconds=20` (`load/README.md`).

### Rush hour

Sunday 10:00, 200 players (50 groups) want the four courts at once, through the gateway (ADR 0014). Each group tries the courts twice round until a hold works. One run per variant on the same machine:

| Saga | Winners confirmed | Sagas started | 409 (court taken) | 429 (gateway) | Everyone answered after |
|---|---|---|---|---|---|
| Epic | 4 / 4 | 372 | 368 | 0 | 6.6 s |
| Phone Tag | 4 / 4 | 4 | 230 | 138 | 762 ms |
| Fairy Tale | 4 / 4 | 4 | 230 | 138 | 1.0 s |
| Time Travel | 4 / 4 | 4 | 230 | 138 | 552 ms |
| Fantasy Fiction | 4 / 4 | 4 | 230 | 138 | 7.6 s |
| Horror Story | 4 / 4 | 4 | 230 | 138 | 2.3 s |
| Parallel | 4 / 4 | 4 | 230 | 138 | 731 ms |
| Anthology | 4 / 4 | 4 | 230 | 138 | 383 ms |

- **Exactly one winner per court.** The Redis hold decides who gets a court, and the losers cost nothing: no charge, no quota.
- **Epic pays for contention inside the saga.** Its orchestrator makes the hold, so every attempt starts a Temporal workflow first. It took 372 workflows to hand out 4 courts. Its groups got no 429s because the bucket refilled while they waited.
- **The first rush broke the infrastructure, not the sagas.** Booking-service's default Redis pool (6 connections, 24 waiting) answered the burst with 500s. The connection pools grew to 50 each against Postgres' 100 connections, so Phone Tag confirmed none of its winners and Time Travel only 1 of 4. The pools are now sized: Postgres pools at most 30 each with `max_connections=300`, and Redis 32 connections with 512 waiting.

Run it yourself: `./mvnw -pl load gatling:test -Dsimulation=RushHourSimulation -Dsaga=epic` (needs the gateway on 8080).

In the lab, scenario *Rush hour* plays twelve groups through the gateway and shows every answer at the club's gate (✓ got a court, ✗ taken, ! turned back). A live run with Anthology had 4 winners, 40 "taken" and 24 "turned back", and every invariant held.

### Tournaments and coach lessons

Two more services, each about one pattern.

- **tournament-service** (ADR 0017) keeps entry lists the way real tournaments do: the strongest entrants get the draw, not the fastest. The entry decision runs under a row lock in Postgres, and a Redis sorted set serves the draw and "where am I". In `TournamentSystemTest`, 20 members enter a draw of 8 at the same moment and the 8 best ratings end up in it, whatever order the entries arrived in.
- **coaching-service** (ADR 0018) runs a saga with a **pivot**:

  ```
  hold court ─ confirm court ─ charge player ══ pivot ══ booked ─ pay coach ┐ settled
                                                                 pay club  ┘ (retried, never undone)
  ```

  The court is confirmed before the money moves, so the charge is the last step that may say no; nothing after it is ever undone. Each payout is a Temporal activity that is retried until the provider pays. In `LessonSystemTest`, the lesson stays booked while the coach cannot be reached, and the club is paid anyway.

A settled lesson can be cancelled until it starts (ADR 0021): a saga of its own whose pivot comes first. Once accepted, the court is given back, the player refunded at once, and the payouts taken back from coach and club, all retried until done. Within 24 hours the club keeps its court fee: a partial refund, and only the coach gives back (ADR 0022).

Both play in the lab (ADR 0019). *Cancelled in time* shows the lesson saga, the charge as its pivot (◆), then the cancellation: the court given back, the player refunded, both payouts reversed, the coach's only once the bank reaches them. *Cup entries* fills the entry board live: stronger players push the weakest of the draw down (↓), and a withdrawal moves the first waiting player up (↑).

| ![A cancelled lesson in the lab: refund and payout reversals after the pivot](docs/screenshots/lab-lesson-cancelled.webp) | ![The entry board of a cup filling up](docs/screenshots/lab-tournament-entry-board.webp) |
|---|---|

## Stack

| Area | Technology |
|---|---|
| Backend | Java 25, Quarkus 3.33 LTS, Maven; hexagonal services, one use case per endpoint, CQRS on one database, contract-first APIs and events |
| Messaging | Apache Kafka 4 (KRaft), Debezium outbox (CDC) |
| Sagas | Temporal (orchestrated), Kafka choreography |
| Data | PostgreSQL 18 (database per service), Redis 8 |
| Observability | OpenTelemetry, Grafana, Tempo, Loki, Prometheus |
| Fault injection | Toxiproxy |
| Contracts | JSON Schema + AsyncAPI (events), OpenAPI (HTTP) with generated clients and server interfaces, Pact, Apicurio schema registry (compatibility in CI) |
| Testing | JUnit 6, Quarkus Dev Services, Testcontainers (Debezium restarts and crashes, full-landscape saga suite), ArchUnit fitness functions |
| Frontend | Angular 22 (signals, zoneless), an isometric SVG map of the system drawn in code, Server-Sent Events from the lab |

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
- [Visual design](docs/VISUAL_DESIGN.md): the lab's layout and how the system map shows every step
- [Architecture decisions](docs/adr/), e.g. [0009 outbox and inbox](docs/adr/0009-transactional-outbox-and-inbox.md), [0010 Epic and Anthology](docs/adr/0010-first-two-sagas-epic-and-anthology.md)
- [Knowledge base](context/index.md) in [Open Knowledge Format](https://github.com/open-knowledge-format/open-knowledge-format)
