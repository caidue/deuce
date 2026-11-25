# 0002: Monorepo with isolated service modules

- Status: accepted
- Date: 2026-11-25

## Context

Deuce has 8 backend services, shared test tooling and an Angular frontend, developed by one person (plus coding agents). The book discusses the coupling that shared code creates between services.

## Options

1. One repository per service
2. Monorepo, Gradle multi-project, services may depend on each other
3. Monorepo, Gradle multi-project, services may **not** depend on each other; only infrastructure libraries are shared

## Decision

Option 3. Services live in `services/*`, shared infrastructure code in `libs/*`. A build-level fitness function (`verifyServiceIsolation`, part of `check`) fails the build if a service declares a dependency on another service. Services communicate only via REST, Kafka or Temporal. Event contracts will be shared as JSON Schemas in `contracts/`, not as Java domain classes.

## Consequences

- One build, one CI pipeline, atomic changes across services.
- Service boundaries are enforced by the build, not by discipline.
- Shared `libs/` must stay small and technical (messaging, telemetry, test support), or they become a hidden coupling point.
