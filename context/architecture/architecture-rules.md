---
type: Fitness Function
title: Architecture rules
description: Architecture rules that the Maven build enforces automatically on every service.
tags: [architecture, archunit, maven, fitness-function]
status: stable
resource: ../../libs/test-support/src/main/java/io/github/caidue/deuce/testsupport/DeuceArchitectureRules.java
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T16:30:00Z"
---

# Build rules

| Rule | Enforced by | Why |
|---|---|---|
| A service must not depend on another service | Maven Enforcer `bannedDependencies` in `services/pom.xml` | Services communicate only via REST, Kafka or Temporal |
| Maven ≥ 3.9.6 and JDK 25 | Maven Enforcer in the root `pom.xml` | Clear error instead of odd compile failures |

# ArchUnit rules (`DeuceArchitectureRules`)

| Rule | Why |
|---|---|
| `HEXAGONAL_ARCHITECTURE` | Adapters → application → domain; inbound and outbound adapters do not depend on each other |
| `DOMAIN_IS_PLAIN_JAVA` | Domain only uses `java..` and itself |
| `APPLICATION_USES_ONLY_STANDARD_APIS` | Application layer only uses CDI, `@Transactional`, logging besides Java and the domain |
| `INBOUND_ADAPTERS_GO_THROUGH_APPLICATION_SERVICES` | Inbound adapters never use ports |
| `EACH_ENDPOINT_CALLS_ONE_APPLICATION_SERVICE` | Every REST or Kafka `@Incoming` method calls exactly one use case or query handler |
| `USE_CASES_HANDLE_THEIR_OWN_COMMAND` | `XyzUseCase` has one public method `handle(XyzCommand)` |
| `QUERY_HANDLERS_HANDLE_THEIR_OWN_QUERY` | `XyzQueryHandler` has one public method `handle(XyzQuery)` |
| `COMMANDS_AND_QUERIES_ARE_RECORDS` | Messages are immutable |
| `APPLICATION_SERVICES_DO_NOT_CALL_EACH_OTHER` | No use case calls another use case or query handler |
| `APPLICATION_SERVICES_ARE_CALLED_ONLY_BY_INBOUND_ADAPTERS` | Only driving adapters start a use case |
| `COMMAND_SIDE_DOES_NOT_USE_QUERY_SIDE` | CQRS: writes decide on aggregates |
| `QUERY_SIDE_BYPASSES_THE_DOMAIN` | CQRS: reads go straight to read models |
| `NO_CYCLES` | No cycles between any two packages |

Background: [hexagonal architecture](hexagonal-architecture.md) and [CQRS](cqrs.md).

Every service has an `ArchitectureTest` that runs all rules. Rules allow empty packages, so they hold from the first commit.

# Testing the rules

`DeuceArchitectureRulesTest` in `libs/test-support` checks the rules themselves: a reference hexagon (`fixtures.good`) must pass every rule, and each package in `fixtures.bad` breaks one rule that must report it. Known gap: calls inside lambdas are not attributed to the endpoint method, so endpoint methods stay imperative.

# Adding a rule

Add a public static `@ArchTest` field to `DeuceArchitectureRules` (it then applies to all services and is checked against the reference hexagon automatically), and add a broken fixture plus a row in `DeuceArchitectureRulesTest.violations()`.
