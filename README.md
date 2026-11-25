# Deuce

**Distributed sagas on a pixel-art tennis court.**

Deuce is a tennis and padel club booking platform, built to learn and show how distributed transactions behave in practice. One booking flow, the doubles split payment, is implemented as all **8 saga variants** from *Software Architecture: The Hard Parts* and runs on real Kafka, Redis, Postgres and Temporal. A Game Boy Color–style UI shows what actually happens, including the failures.

![Phase 0 club scene](docs/images/phase0-club.png)

> Status: **Phase 1** (core domain). Players can hold, confirm and cancel courts; booking events travel through a transactional outbox and Debezium to Kafka and are processed exactly once by the notification service. No saga yet, and the scene above is still a placeholder.

## Stack

| Area | Technology |
|---|---|
| Backend | Java 25, Quarkus 3.33 LTS, Maven; hexagonal services, one use case per endpoint, CQRS on one database, contract-first APIs and events |
| Messaging | Apache Kafka 4 (KRaft), Debezium outbox (CDC) |
| Sagas | Temporal (orchestrated), Kafka choreography |
| Data | PostgreSQL 18 (database per service), Redis 8 |
| Observability | OpenTelemetry, Grafana, Tempo, Loki, Prometheus |
| Fault injection | Toxiproxy |
| Testing | JUnit 6, Quarkus Dev Services, Testcontainers (Debezium restarts and crashes), ArchUnit fitness functions |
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
- [Architecture decisions](docs/adr/)
- [Knowledge base](context/index.md) in [Open Knowledge Format](https://github.com/open-knowledge-format/open-knowledge-format)
