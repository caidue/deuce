# 0006: Hexagonal architecture with one use case per endpoint

- Status: accepted
- Date: 2026-11-25

## Context

Every service will implement saga steps, compensations and idempotency rules by hand. These must be easy to find, test and compare between the 8 saga variants. Classic layered services tend to grow "service" classes with many methods that call each other, which hides which endpoint does what and couples use cases.

## Options

1. Layered architecture (`api` → `application` → `domain` ← `infrastructure`), free-form application services
2. Hexagonal architecture (ports and adapters), free-form application services
3. Hexagonal architecture with exactly one use case and one command per endpoint, and no calls between use cases

## Decision

Option 3. Each service is a hexagon:

- `domain`: plain Java (aggregates, value objects, domain events). No framework imports.
- `application.command`: one `XyzCommand` record and one `XyzUseCase` per write endpoint. The use case has exactly one public method, `handle(XyzCommand)`. Write-side ports live in `application.command.port`.
- `application.query`: one `XyzQuery` record and one `XyzQueryHandler` per read endpoint, with `handle(XyzQuery)`. Views in `application.query.view`, read-side ports in `application.query.port` (see ADR 0007).
- `adapter.in`: driving adapters (REST resources, Kafka consumers, Temporal activities). Each endpoint method calls exactly one application service and never touches a port.
- `adapter.out`: driven adapters (persistence, Redis, Kafka, REST clients) that implement the ports.
- Application services never call other application services, and only inbound adapters call them. Shared behaviour goes into the domain or behind a port.
- The application layer may use CDI, `@Transactional` and logging, nothing else from frameworks.
- Packages are free of cycles. Types that ports and use cases share go into the domain (write side) or `application.query.view` (read side).

The use case class is its own inbound port. There is no extra interface per use case, because each has exactly one implementation and one caller.

All rules are ArchUnit fitness functions in `libs/test-support` (`DeuceArchitectureRules`) and run in every service's `ArchitectureTest`. A reference hexagon and one broken fixture per rule prove that each rule catches its violation.

## Consequences

- An endpoint, its command and its use case are found by name. A saga step in a Kafka consumer or a Temporal activity is just another inbound adapter calling one use case.
- More small classes and mapping code (JPA entity ↔ aggregate, request ↔ command).
- A flow that needs several steps is not chained through use cases. It is a saga: an orchestrator (Temporal) or events (Kafka) call one use case per step, which is exactly what the project is meant to show.
- Endpoint methods should stay imperative (they run on virtual threads): ArchUnit does not see calls made inside lambdas, so the "one call" rule could be bypassed there.
