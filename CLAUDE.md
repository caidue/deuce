# Deuce: guide for coding agents

Tennis club booking platform for learning and showing distributed sagas (all 8 variants from *Software Architecture: The Hard Parts*) on Kafka, Redis, Postgres and Temporal, with a lab UI that plays every saga step on an isometric map of the system (ADR 0026).

Read first: `context/index.md` (knowledge base), `docs/PLAN.md` (phases), `docs/VISUAL_DESIGN.md` (UI concept), `docs/adr/` (decisions).

## Commands

```bash
docker compose -f infra/compose/compose.yaml up -d   # infrastructure; connect-init registers the Debezium connectors, schema-registry-init the contracts
docker compose -f infra/compose/compose.yaml run --rm schema-registry-init   # after changing a contract: rejected if old consumers cannot read it (ADR 0016)
./mvnw verify                                         # backend (JDK 25, Docker): unit, Quarkus, Pact and system tests
./mvnw verify -DskipSystemTests                       # without the full-landscape saga suite (system-tests)
./mvnw -pl load gatling:test -Dsaga=parallel -Drate=10 -Dseconds=20   # load benchmark, against the running stack
./mvnw -pl load gatling:test -Dsimulation=RushHourSimulation -Dsaga=epic   # 200 players, one slot, through the gateway
./mvnw -pl services/booking-service -am quarkus:dev   # one service in dev mode, against the compose stack
./mvnw package -DskipTests -Dquarkus.container-image.build=true   # images deuce/<service>:<version> with Jib (ADR 0023)
infra/k8s/k3d-up.sh                                   # local cluster: k3d + both Helm charts, gateway on :9080 (ADR 0024)
cd frontend && nvm use && npm ci && npm start         # frontend on :4200 (Node 24)
cd frontend && npx ng test --watch=false              # frontend tests (Vitest)
cd frontend && npm run image                          # UI image deuce/frontend:<version> (jwebserver, ADR 0025)
```

## Layout

- `services/*`: Quarkus 3.33 LTS services (Java 25). Base package `io.github.caidue.deuce.<service>`.
- `libs/*`: small technical libraries, group `io.github.caidue.deuce.libs`, package `io.github.caidue.deuce.lib.<name>`. `libs/test-support`: ArchUnit rules (`DeuceArchitectureRules`, `BoundaryRules`, `ModuleClasses`) plus a reference hexagon and broken fixtures in its tests. `libs/inbox`: idempotent consumer. `libs/saga-telemetry`: saga step reports to `lab.saga-steps` (`SagaStep.v2`: step names are free, ADR 0019).
- `contracts/`: event schemas (`events/<owner>/<event>.v<n>.json`), command schemas (`commands/<participant>/<command>.v<n>.json`, sent by saga-orchestrator) and `asyncapi.yaml`; services generate classes from them with `jsonschema2pojo-maven-plugin`.
- `infra/k8s/`: Helm charts (ADR 0024). `deuce-infra` (Postgres, Kafka, Redis, Temporal, Connect, Toxiproxy; init SQL and connectors are symlinks into `infra/compose`), `deuce` (one entry per service under `services:` in `values.yaml`; a new service adds one, with env as in `DeuceStack`; the UI; a new gateway route also goes into `ingress.gatewayPaths`, CI compares them).
- `infra/compose/debezium/<service>-outbox.json`: one Debezium connector per service with an outbox (booking, player, payment, weather, tournament, coaching).
- `contracts/openapi/*.yaml`: HTTP between services. Providers implement generated interfaces (`quarkus-openapi-generator-server`, `use=openapitools`), consumers use generated REST clients. `contracts/pacts/`: consumer pacts, committed.
- `system-tests`: starts the landscape once (`DeuceStack.shared()`) with Testcontainers from the built `quarkus-app` folders, runs the saga failure suite for every variant and a lab run per variant. Needs `./mvnw package` (or a full build) first.
- Every service has an `ArchitectureTest` with `@AnalyzeClasses(locations = ModuleClasses.class)`, `BoundaryRules.service("<package>")` and `DeuceArchitectureRules`. A new service copies it.
- `pom.xml`: Quarkus BOM and all backend versions. `services/pom.xml`: common extensions, the service isolation rule and the image settings (Jib, base `eclipse-temurin:25-jre`, user 185, ADR 0023). Container image versions are pinned in `infra/compose/compose.yaml`; `infra/k8s/deuce-infra/values.yaml` uses the same ones (CI checks it).
- `load`: Gatling simulation (one saga variant per run, end to end); not run by `verify`. `docs/sagas/`: one page per saga variant.
- `frontend`: Angular 22, standalone components, signals, zoneless. The isometric system map is SVG from our own geometry module (`src/app/stage`: `iso.ts`, `topology.ts`, `system-stage.ts`), driven by the `SagaLab` store (`src/app/lab`); design tokens for the light and dark theme in `src/styles.css` (ADR 0027). No game engine, no icon library (ADR 0026).
- `context/`: OKF v0.3 knowledge base. `docs/adr/`: architecture decisions.

## Rules

- Services never depend on other services' code (Maven Enforcer in `services/pom.xml`). They talk via REST, Kafka or Temporal.
- Hexagon per service (ADR 0006): `domain` (plain Java) ← `application` ← `adapter.in` / `adapter.out`.
- One endpoint = one command record + one use case (`XyzCommand` + `XyzUseCase` in `application.command`, single public `handle(XyzCommand)`). Reads: `XyzQuery` + `XyzQueryHandler` in `application.query`, views in `application.query.view`.
- Application services never call each other; only inbound adapters call them; endpoints never touch ports.
- CQRS on one database (ADR 0007): the write side uses aggregates + Hibernate entities, the read side plain SQL into views and never touches the domain.
- Ports: `application.command.port` (write), `application.query.port` (read). No package cycles.
- Service boundaries (ADR 0008): no shared kernel, no shared DTO jar, no shared service. Shared libs only if technical and allowlisted in `services/pom.xml` (`test-support` in test scope; `inbox`, `saga-telemetry`).
- Each service uses only its own Postgres login (`<service>_app`) and database, with a pool of at most 30 (`quarkus.datasource.jdbc.max-size`); all pools must fit Postgres' `max_connections` (300, ADR 0014).
- Contracts first: change the schema in `contracts/` (JSON Schema for events, OpenAPI for HTTP), then regenerate. Generated contract classes live in `adapter..contract` packages and are only used by adapters. Consumers ignore unknown fields; breaking changes get a new versioned schema. The schema registry (Apicurio, ADR 0016, rule FORWARD_TRANSITIVE) enforces it in CI: a `.v<n>` schema may gain fields, never lose or retype one or gain an enum value; an OpenAPI file (BACKWARD_TRANSITIVE) may gain endpoints, never lose one.
- Events (ADR 0009): use case → publisher port → messaging adapter maps the domain event to the contract class and fires a `debezium-quarkus-outbox` `ExportedEvent` (type `<Event>.v<n>`, aggregate type = owning service). Never write to Kafka directly from a producer.
- Consumers: `isolation.level=read_committed` (Debezium writes in Kafka transactions), one `@Incoming` method per channel, `@Transactional`, skip unknown `eventType`s, then `if (inbox.firstDelivery(id header, "<service>.<handler>")) useCase.handle(command);`. Add `db/inbox` to `quarkus.flyway.locations`.
- Sagas (ADR 0010, ADR 0012): one endpoint and use case per variant under `/doubles-bookings/<variant>` (all eight: `epic`, `phone-tag`, `fairy-tale`, `time-travel`, `fantasy-fiction`, `horror-story`, `parallel`, `anthology`); `SagaTypeRouting` maps `X-Saga-Type`. Every participant step and compensation is idempotent; business answers are results, technical failures are exceptions (retried). Choreography handlers only react to the choreographed types (`ChoreographedSagas`). The sync choreography is a REST call chain (`/doubles-booking-chain` in player and payment); never hold a transaction across a call in it. A use case that waits for other services reads through `DoublesReading` (fresh transaction per read). Orchestrated saga logic is plain Java in `saga-orchestrator` `application.saga`; Temporal workflows and activities are inbound adapters. A participant use case reports each step it performs for the first time through its `SagaStepLog` port (ADR 0011). The lesson saga (ADR 0018) runs in coaching-service on its own Temporal task queue `lessons`: compensatable steps, the charge as pivot, then payouts retried until paid; never put a step that can say no after the pivot. Undoing a saga past its pivot is a new saga with its pivot first (lesson cancellation, ADR 0021).
- Pact (ADR 0015): every contract has one. A consumer test writes `contracts/pacts/<consumer>-<provider>.json`; the provider's verification test replays it. Message providers are named `<service>-events`, `saga-orchestrator-commands` and `saga-telemetry`; HTTP providers by the service name. Message consumer tests feed the real Kafka consumer method; provider tests produce the message with the real outbox mapping. After changing a consumer pact, run the consumer's tests, commit the file, then the provider verifies it. Use fixed example values so the file is stable.
- Config: `%dev,prod` point at the compose stack with the service's own login; `%test` uses Dev Services (no URLs set).
- Prefer established libraries for mechanisms (Debezium outbox + `debezium-quarkus-outbox`, Temporal, SmallRye Fault Tolerance, Quarkus Redis client). Saga steps, compensations and idempotency rules are written by hand on purpose.
- New significant decision → new ADR from `docs/adr/0000-template.md`.
- UI: map, icons and logo are drawn in code; an added asset must be original or CC0. One colour per kind of message (REST blue, Kafka amber, compensation violet, refused red); colours only as tokens defined for both themes; every animation comes from a reported step. A new component gets a fixed place in `topology.ts`.

## Workflow

- Commits: concise Conventional Commits (`feat(booking): add slot hold`), short subject, no body unless needed.
- Never push. The owner reviews and pushes.
- After every significant change, update `context/`: edit or add the concept files, the folder `index.md`, and a dated entry in the folder `log.md` (newest first). Bump `generated.at` on concepts whose content changed.

## Ports

| Port | What |
|---|---|
| 8080 | gateway: routes `/courts`, `/bookings`, `/doubles-bookings`, `/players`, `/notifications`, `/weather`, `/lab`, `/tournaments`, `/coaches`, `/lessons`; booking attempts limited per `X-Player-Id` (429, ADR 0014) |
| 8101–8109 | booking, player, payment, saga-orchestrator, notification, weather, lab, tournament, coaching |
| | booking API: `GET /courts`, `GET /courts/{id}/availability?date=`, `POST /bookings` (optional client-chosen `bookingId`: a repeat returns the same hold, ADR 0020), `GET /bookings/{id}`, `POST /bookings/{id}/confirmation`, `POST /bookings/{id}/cancellation`, `POST /doubles-bookings` (`X-Saga-Type`), `GET /doubles-bookings/{id}` |
| | lab controls: `PUT /psp/faults` on payment-service (decline players, add delay, unreachable payees); `PUT /players/{id}` on player-service (membership, rating) |
| | tournaments (ADR 0017): `POST /tournaments`, `GET /tournaments/{id}` (draw and waitlist), `POST /tournaments/{id}/entries`, `GET` and `POST …/entries/{player}/withdrawal` |
| | lessons (ADR 0018): `GET /coaches`, `PUT /coaches/{id}`, `POST /lessons` (waits for BOOKED or FAILED), `GET /lessons/{id}`, `POST /lessons/{id}/cancellation` (ADR 0021; within 24 h the club keeps the court fee, ADR 0022); payouts `POST /payouts` and `POST /payout-reversals`, partial `POST /refunds` (`amountCents`) on payment-service |
| | weather API (`contracts/openapi/weather-service.yaml`): `POST /weather/rain` (`{startsAt, endsAt}`), `GET /weather/rain` (ADR 0013) |
| | lab API: `POST /lab/runs` (`{scenario, sagaType}`; scenarios `EVERYONE_PAYS`, `PAYMENT_DECLINED`, `NO_MEMBERSHIP`, `SLOW_PAYMENT`, `MUDDY_ROAD`, `BANK_UNREACHABLE`, `RAIN`, `RUSH_HOUR` through the gateway; `LESSON_COACH_UNREACHABLE`, `LESSON_DECLINED`, `LESSON_CANCELLED`, `LESSON_CANCELLED_LATE`, `TOURNAMENT_ENTRIES` with a fixed saga type, ADR 0019), `GET /lab/runs`, `GET /lab/runs/{id}` (recording), `GET /lab/sagas/{id}/steps`, `GET /lab/stream` (SSE) |
| 4200 | frontend dev server |
| 9080 | k3d cluster `deuce`: the UI, API paths to the gateway (Ingress) |
| 29092 | Kafka (host listener; `kafka:9092` inside compose) |
| 5432 / 6379 | Postgres / Redis |
| 8083 | Kafka Connect + Debezium |
| 7233 / 8233 | Temporal gRPC / Temporal UI |
| 8090 | Kafka UI |
| 8091 | Schema registry (Apicurio, `/apis/registry/v3`, ADR 0016) |
| 3000 / 4317 / 4318 | Grafana / OTLP gRPC / OTLP HTTP |
| 8474 / 18103 | Toxiproxy API / proxy saga-orchestrator → payment-service |
