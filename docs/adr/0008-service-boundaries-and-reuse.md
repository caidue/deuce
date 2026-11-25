# 0008: Service boundaries, shared code and contracts

- Status: accepted (enforcement implemented; contracts follow in phases 1 and 2, see "Rollout")
- Date: 2026-11-25

## Context

Deuce is a monorepo with 8 microservices. A monorepo makes it easy to couple services by accident: a shared "common" jar with domain classes, a shared DTO module, a service reading another service's tables. Each of these turns the system into a distributed monolith where services can no longer change and deploy on their own.

*Software Architecture: The Hard Parts* compares four ways to reuse code between services (code replication, shared library, shared service, sidecar) and two kinds of contracts (strict and loose, with consumer-driven contracts as a way to keep loose contracts verified).

## Options

1. **Shared kernel:** a shared domain library (`Player`, `Money`, `BookingId` …) used by all services
2. **Shared service:** common logic behind a runtime service that others call
3. **Shared DTO jar:** one Java module with all event and API classes
4. **No shared domain code:** small technical libraries only, contracts as schema files from which each service generates its own classes

## Decision

Option 4.

### Shared code

- **No shared kernel.** Each service has its own model of the concepts it needs ("player" in booking is not the player in player-service). Small value objects such as `PlayerId` or `Money` are copied, not shared.
- **No shared service.** No domain logic needs one; the gateway and lab-service are infrastructure and own no domain.
- **Shared libraries only if technical, rarely changing and small**, one library per concern:
  - `libs/test-support` (test scope): ArchUnit rules.
  - `libs/inbox`: the idempotent consumer, written by hand once. A `processed_message` table per service database, and an imperative API used by inbound messaging adapters, roughly `if (inbox.firstDelivery(messageId, consumer)) useCase.handle(command);` inside the adapter's transaction. The API has no callback, so the endpoint rule in ArchUnit still sees the single use case call.
  - `libs/saga-telemetry` (phase 3): emits saga step events for the lab.
- Adding a library needs a deliberate change to the allowlist in `services/pom.xml`.

### Contracts

- **Contract first** for everything that crosses a service boundary. `contracts/` is the single source of truth:
  - Events: one JSON Schema per event and version (`contracts/events/<owner>/<event>.v<n>.json`), described per topic in `contracts/asyncapi.yaml`.
  - HTTP between services: one OpenAPI file per provider (`contracts/openapi/<service>.yaml`).
- **Each service generates its own classes** at build time into its own package (`…<service>.adapter.<in|out>.<channel>.contract`): `jsonschema2pojo-maven-plugin` for events, `quarkus-openapi-generator` for REST clients, and generated JAX-RS interfaces that provider resources implement. Generated code is never committed and never shared as a jar.
- Contract classes are wire formats: only adapters use them. Adapters map them to commands and queries.
- **Tolerant reader:** consumers ignore unknown fields, so adding a field never breaks anyone. Breaking changes get a new versioned schema file, and producer and consumers migrate one by one.
- **Pact** consumer-driven contract tests check that providers produce what consumers actually use: message pacts for Kafka, HTTP pacts for REST. Pact files live in the repo; no broker is needed while everything is in one repo.

### Enforcement

| Level | Rule |
|---|---|
| Maven | Services never depend on services (exists). Libraries get their own group `io.github.caidue.deuce.libs` and a `libs/pom.xml` parent that bans every service artifact. Services may only use allowlisted libraries, each in a fixed scope (`test-support` only in `test`). |
| ArchUnit | Every class of a service module lives under `io.github.caidue.deuce.<service>..` and never references another service's package (a custom import option scans only the module's own classes, so copied classes are caught). Libraries contain no `domain` or `application` packages and never reference a service. Contract classes are used only in adapters. The endpoint rule also recognises methods that implement a generated, annotated JAX-RS interface. |
| Postgres | One login per service (`booking_app`, …) that owns its database and may connect to nothing else. notification-service gets a database for its inbox table. |
| Kafka | A topic has one owning producer (`<owner>.events`), via one Debezium connector per service. Kafka ACLs when deploying to Kubernetes (phase 6). |

## Rollout

- Maven, ArchUnit and Postgres rules: **done** before phase 1. `libs/pom.xml` and the allowlist in `services/pom.xml`; `BoundaryRules` with `ModuleClasses` in every `ArchitectureTest`; `CONTRACT_CLASSES_STAY_IN_ADAPTERS` and interface-aware endpoints in `DeuceArchitectureRules`; logins in `infra/compose/postgres/init/01-databases.sql`. Library code lives under `io.github.caidue.deuce.lib..`.
- `contracts/` with the first event (`booking.events`), the event generator setup and `libs/inbox`: phase 1.
- OpenAPI contracts for player-service and payment-service, generated clients and interfaces, and the first Pact tests: phase 2.

## Consequences

- Services can be changed, built and deployed one at a time; a contract change shows every affected service at compile time in one build.
- Some code exists several times on purpose (value objects, generated classes). That is the price of independence.
- More build tooling: two generators and Pact. Schemas must be written by hand (OpenAPI YAML is verbose).
- `libs/inbox` changes require rebuilding all consumers. It must stay tiny and stable.
