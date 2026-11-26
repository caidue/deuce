---
type: Architecture Decision Summary
title: Service boundaries, shared code and contracts
description: What Deuce services may share (small technical libraries, schema files) and what they may not (domain code, DTO jars, databases), and how this is enforced.
tags: [architecture, microservices, contracts, shared-library, pact]
status: stable
resource: ../../docs/adr/0008-service-boundaries-and-reuse.md
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T20:00:00Z"
---

# What is shared

| Kind | Allowed | Examples |
|---|---|---|
| Shared kernel (domain classes) | No | Each service has its own `PlayerId`, `Money` … |
| Shared service | No | Gateway and lab-service are infrastructure, not shared domain logic |
| Shared DTO jar | No | Contract classes are generated per service |
| Technical libraries | Yes, allowlisted | `libs/test-support` (test scope), `libs/inbox`, later `libs/saga-telemetry` |
| Contracts | Yes, as schema files | `contracts/events/*.json` (JSON Schema), `contracts/asyncapi.yaml`, `contracts/openapi/<service>.yaml` |

# Contracts first

1. Change the schema in `contracts/`.
2. Each producer and consumer regenerates its own classes at build time (jsonschema2pojo for events, quarkus-openapi-generator for REST clients and server interfaces) into `…<service>.adapter..contract`.
3. Only adapters use contract classes; they map them to commands and queries of the [hexagon](hexagonal-architecture.md).
4. Consumers ignore unknown fields (tolerant reader). Breaking changes get a new versioned schema (`.v2.json`).
5. Pact consumer-driven contract tests check that providers produce what consumers actually use, for Kafka messages and HTTP.

# Inbox library

`libs/inbox` is the idempotent consumer, written by hand once: a `processed_message` table in each consuming service's database and an imperative check (`firstDelivery(messageId, consumer)`) that the inbound messaging adapter calls before its single use case, in one transaction.

# Enforcement

- Maven: services never depend on services; libs never depend on services; services only use allowlisted libs in fixed scopes.
- ArchUnit: a service's classes live only in its own base package and never reference another service; libs contain no domain or application code; contract classes only in adapters.
- Postgres: one login per service, limited to its own database.
- Kafka: one owning producer per topic; ACLs in phase 6.

Status: all of it is in place. Events: `contracts/events/{booking,player,payment,lab}`, each consumer generating only the schemas it reads (`sourcePaths`). HTTP: `contracts/openapi/{booking-service,player-service,payment-service,saga-orchestrator}.yaml`, providers implementing generated JAX-RS interfaces, consumers using generated REST clients. Pact: saga-orchestrator → payment-service (HTTP), payment-service ← player-service (QuotaReserved message), and lab-service → booking-service (public doubles API, availability), player-service (registration, quota) and payment-service (faults, charges), all HTTP; files in `contracts/pacts`. booking-service's public API is served through SagaTypeRouting, so its Pact verification (not a generated interface) keeps it honest. Each provider verification test names its consumer with `@Consumer` when one provider has message and HTTP pacts; see [testing](../operations/testing.md). Details in [architecture rules](architecture-rules.md).
