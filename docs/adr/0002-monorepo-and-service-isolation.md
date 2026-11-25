# 0002: Monorepo with isolated service modules

- Status: accepted
- Date: 2026-11-25 (enforcement moved from Gradle to Maven, see [0005](0005-quarkus-and-maven.md))

## Context

Deuce has 8 backend services, shared test tooling and an Angular frontend, developed by one person (plus coding agents). The book discusses the coupling that shared code creates between services.

## Options

1. One repository per service
2. Monorepo, multi-module build, services may depend on each other
3. Monorepo, multi-module build, services may **not** depend on each other; only infrastructure libraries are shared

## Decision

Option 3. Services live in `services/*`, shared infrastructure code in `libs/*`. A build-level fitness function fails the build if a service depends on another service: a Maven Enforcer `bannedDependencies` rule in `services/pom.xml` bans the `io.github.caidue.deuce.services` group, so it also catches transitive dependencies. Services communicate only via REST, Kafka or Temporal. Event contracts will be shared as JSON Schemas in `contracts/`, not as Java domain classes.

## Consequences

- One build, one CI pipeline, atomic changes across services.
- Service boundaries are enforced by the build, not by discipline.
- Shared `libs/` must stay small and technical (messaging, telemetry, test support), or they become a hidden coupling point.
