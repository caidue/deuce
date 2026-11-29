# Directory Update Log

## 2026-11-29

**Updated** frontend: light and dark themes, a palette of its own (ADR 0027).

## 2026-11-27

**Updated** frontend: isometric SVG system map and the new lab layout; Phaser and the pixel assets removed (ADR 0026). Updated tech stack and Temporal.

**Updated** frontend: image and serving in the cluster (ADR 0025).

**Updated** tech stack: k3d, k3s and Helm for the local cluster (ADR 0024).

## 2026-11-26

**Updated** Kafka: `tournament.events`, `coaching.events`.

**Updated** schema registry: BACKWARD_TRANSITIVE rule for the group `api` (ADR 0016, corrected).

**Updated** Redis (tournament entry lists) and Temporal (lesson saga in coaching-service).

**Added** schema registry (Apicurio, ADR 0016); updated tech stack and Postgres (`schema_registry` login).

**Updated** Redis: the gateway's Bucket4j buckets (ADR 0014) and pool sizing for a rush.

**Updated** Kafka: `weather.events`.

**Updated** frontend: saga cube, comparison view, chronological steps list.

**Updated** frontend: replays show recorded network faults.

**Updated** Debezium, observability, Kafka: the relay has its own spans (OpenTelemetry agent in Connect); the hand-made traceparent column is gone.

**Updated** frontend: the lab UI (store, panels, scene driven by saga steps, replays).

**Updated** Kafka: `lab.saga-steps`, created by `kafka-init`.

**Updated** Debezium (exactly-once source support and its settings).

**Updated** Temporal (implementation), Kafka (topics, channel per event type), Debezium and Postgres (player and payment outboxes), tech stack (Temporal, OpenAPI generator, Pact).

## 2026-11-25

**Updated** Debezium (connector, login, pitfalls), Kafka (topics, headers, volume fix, no auto-create), Redis (hold keys and release), Postgres (Flyway, debezium login, publications), observability (end-to-end traces through the outbox), tech stack (phase 1 libraries).

**Updated** Postgres (per-service logins, `notification` database) and Maven build (libs parent, library allowlist).

**Switched** Quarkus from 4.0.1 to 3.33.4.2 LTS, so the Debezium outbox and Temporal extensions can be used (ADR 0005). **Updated** tech stack, Quarkus and Debezium.

**Switched** backend from Spring Boot and Gradle to Quarkus 4.0.1 and Maven 3.9.16 (ADR 0005). **Added** Quarkus and Maven build. **Updated** tech stack, Debezium and Redis.

**Created** tech stack and one concept per core technology. Versions verified against Maven Central, npm and Docker Hub on this date.
