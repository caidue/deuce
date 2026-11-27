# Directory Update Log

## 2026-11-27

**Redesigned** the UI: an isometric map of the real system replaces the pixel-art club, with a numbered lab layout (ADR 0026).

**Started** phase 6: container images (ADR 0023), a local Kubernetes cluster with two Helm charts (ADR 0024), the UI in it (ADR 0025).

## 2026-11-26

**Implemented** phase 2: player-service, payment-service, the doubles split payment as Epic (Temporal) and Anthology (choreography) sagas, HTTP contracts, Pact, and a system test suite for both (ADR 0010).

## 2026-11-25

**Implemented** phase 1: booking lifecycle with Redis holds, transactional outbox relayed by Debezium, inbox in notification-service, traces through the outbox (ADR 0009).

**Enforced** service boundaries with Maven Enforcer, ArchUnit and per-service Postgres logins (ADR 0008).

**Decided** service boundaries, shared code and contract-first contracts (ADR 0008).

**Switched** the backend to Quarkus and Maven, with hexagonal services, one use case per endpoint and CQRS on one database (ADRs 0005–0007).

**Created** the knowledge base with domain, architecture, technology, operations and conventions sections (phase 0).
