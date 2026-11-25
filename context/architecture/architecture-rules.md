---
type: Fitness Function
title: Architecture rules
description: Architecture rules that the Maven build enforces automatically on every service.
tags: [architecture, archunit, maven, fitness-function]
status: stable
resource: ../../libs/test-support/src/main/java/io/github/caidue/deuce/lib/testsupport/DeuceArchitectureRules.java
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T00:30:00Z"
---

# Build rules

| Rule | Enforced by | Why |
|---|---|---|
| A service must not depend on another service | Maven Enforcer `bannedDependencies` in `services/pom.xml` | Services communicate only via REST, Kafka or Temporal |
| Services use only allowlisted libraries, in a fixed scope | Maven Enforcer allowlist in `services/pom.xml` | No shared domain code sneaks in as a "common" lib |
| A library must not depend on a service | Maven Enforcer in `libs/pom.xml` | Libraries stay reusable and technical |
| A service only reaches its own database | One Postgres login per service | Database per service holds at runtime |
| Maven ≥ 3.9.6 and JDK 25 | Maven Enforcer in the root `pom.xml` | Clear error instead of odd compile failures |

# ArchUnit boundary rules (`BoundaryRules`)

| Rule | Why |
|---|---|
| `BoundaryRules.service("<package>")` | Every class of the module lives under `io.github.caidue.deuce.<package>..` (catches classes copied from another service) and never references another service's package |
| `BoundaryRules.library()` | Library classes live under `io.github.caidue.deuce.lib..`, contain no `domain` or `application` packages, and never reference a service |

Both import the module's `target/classes` by location (`ModuleClasses`), not by package, so classes in unexpected packages are seen too.

# ArchUnit hexagon rules (`DeuceArchitectureRules`)

| Rule | Why |
|---|---|
| `HEXAGONAL_ARCHITECTURE` | Adapters → application → domain; inbound and outbound adapters do not depend on each other |
| `DOMAIN_IS_PLAIN_JAVA` | Domain only uses `java..` and itself |
| `APPLICATION_USES_ONLY_STANDARD_APIS` | Application layer only uses CDI, `@Transactional`, logging besides Java and the domain |
| `INBOUND_ADAPTERS_GO_THROUGH_APPLICATION_SERVICES` | Inbound adapters never use ports |
| `EACH_ENDPOINT_CALLS_ONE_APPLICATION_SERVICE` | Every REST or Kafka `@Incoming` method calls exactly one use case or query handler; also resource methods that implement a generated, annotated JAX-RS interface |
| `CONTRACT_CLASSES_STAY_IN_ADAPTERS` | Classes in `..contract..` packages live in adapters and only adapters use them |
| `USE_CASES_HANDLE_THEIR_OWN_COMMAND` | `XyzUseCase` has one public method `handle(XyzCommand)` |
| `QUERY_HANDLERS_HANDLE_THEIR_OWN_QUERY` | `XyzQueryHandler` has one public method `handle(XyzQuery)` |
| `COMMANDS_AND_QUERIES_ARE_RECORDS` | Messages are immutable |
| `APPLICATION_SERVICES_DO_NOT_CALL_EACH_OTHER` | No use case calls another use case or query handler |
| `APPLICATION_SERVICES_ARE_CALLED_ONLY_BY_INBOUND_ADAPTERS` | Only driving adapters start a use case |
| `COMMAND_SIDE_DOES_NOT_USE_QUERY_SIDE` | CQRS: writes decide on aggregates |
| `QUERY_SIDE_BYPASSES_THE_DOMAIN` | CQRS: reads go straight to read models |
| `NO_CYCLES` | No cycles between any two packages |

Background: [hexagonal architecture](hexagonal-architecture.md) and [CQRS](cqrs.md).

Every service has an `ArchitectureTest` that runs the boundary rule for its package and all hexagon rules; `libs/test-support` runs the library rule on itself. Rules allow empty packages, so they hold from the first commit.

# Testing the rules

`DeuceArchitectureRulesTest` and `BoundaryRulesTest` in `libs/test-support` check the rules themselves: a reference hexagon (`fixtures.good`) must pass every rule, each package in `fixtures.bad` breaks one rule that must report it, and `fixtures.boundary` holds clean and broken service and library scenarios. Known gap: calls inside lambdas are not attributed to the endpoint method, so endpoint methods stay imperative.

# Patterns the rules lead to

- Logic shared by several use cases goes into a helper in `application.command` that is not named `UseCase` (`DoublesHolding`, `Charging`), or into the domain.
- Temporal workflows and activities are inbound adapters (`adapter.in.temporal`): each activity method runs one use case; the saga logic itself is plain Java in `application.saga` and the workflow hands it the activity stubs.
- A Kafka topic with several event types gets one channel (and consumer group) per handled type, so each `@Incoming` method runs one use case.
- Outbound adapters never use inbound adapter classes (a timeout is a `PENDING` outcome of the port, not an exception class shared with the REST layer).

# Adding a rule

Add a public static `@ArchTest` field to `DeuceArchitectureRules` (it then applies to all services and is checked against the reference hexagon automatically), and add a broken fixture plus a row in `DeuceArchitectureRulesTest.violations()`.
