# Deuce: guide for coding agents

Tennis club booking platform for learning and showing distributed sagas (all 8 variants from *Software Architecture: The Hard Parts*) on Kafka, Redis, Postgres and Temporal, with a Game Boy Color–style pixel UI.

Read first: `context/index.md` (knowledge base), `docs/PLAN.md` (phases), `docs/VISUAL_DESIGN.md` (UI concept), `docs/adr/` (decisions).

## Commands

```bash
docker compose -f infra/compose/compose.yaml up -d   # infrastructure
./gradlew build                                       # backend: compile, tests, ArchUnit, service isolation
./gradlew :services:booking-service:bootRun           # run one service
cd frontend && nvm use && npm ci && npm start         # frontend on :4200 (Node 24)
cd frontend && npx ng test --watch=false              # frontend tests (Vitest)
```

## Layout

- `services/*`: Spring Boot 4 services (Java 25). Base package `io.github.caidue.deuce.<service>`.
- `libs/test-support`: shared ArchUnit rules (`DeuceArchitectureRules`).
- `buildSrc`: convention plugins `deuce.java-conventions`, `deuce.spring-service`.
- `gradle/libs.versions.toml`: all backend versions. Container image versions are pinned in `infra/compose/compose.yaml`.
- `frontend`: Angular 22 + Phaser 4. Phaser renders only the world (`src/app/world`), Angular renders all panels.
- `context/`: OKF v0.3 knowledge base. `docs/adr/`: architecture decisions.

## Rules

- Services never depend on other services' code (enforced by `verifyServiceIsolation`). They talk via REST, Kafka or Temporal.
- Package layers per service: `api` → `application` → `domain` ← `infrastructure`. `domain` stays framework-free (ArchUnit).
- Prefer established libraries for mechanisms (Debezium outbox, Temporal, Resilience4j, Redisson). Saga steps, compensations and idempotency rules are written by hand on purpose.
- New significant decision → new ADR from `docs/adr/0000-template.md`.
- Pixel art: original or CC0 only, recorded in `frontend/public/assets/pixel/CREDITS.md`. Nothing copied from existing games.

## Workflow

- Commits: concise Conventional Commits (`feat(booking): add slot hold`), short subject, no body unless needed.
- Never push. The owner reviews and pushes.
- After every significant change, update `context/`: edit or add the concept files, the folder `index.md`, and a dated entry in the folder `log.md` (newest first). Bump `generated.at` on concepts whose content changed.

## Ports

| Port | What |
|---|---|
| 8080 | gateway |
| 8101–8107 | booking, player, payment, saga-orchestrator, notification, weather, lab |
| 4200 | frontend dev server |
| 29092 | Kafka (host listener; `kafka:9092` inside compose) |
| 5432 / 6379 | Postgres / Redis |
| 8083 | Kafka Connect + Debezium |
| 7233 / 8233 | Temporal gRPC / Temporal UI |
| 8090 | Kafka UI |
| 3000 / 4317 / 4318 | Grafana / OTLP gRPC / OTLP HTTP |
| 8474 | Toxiproxy API |
