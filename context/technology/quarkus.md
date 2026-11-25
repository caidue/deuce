---
type: Technology
title: Quarkus
description: Quarkus 4 is the Java framework for all Deuce backend services.
tags: [technology, quarkus, java, backend]
status: stable
resource: ../../services/pom.xml
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T16:30:00Z"
---

# Why

Build-time CDI (ArC), fast startup and low memory (useful on a small home server and Kubernetes), and Dev Services: tests and dev mode start Postgres, Kafka and Redis containers without setup. Chosen over Spring Boot in ADR 0005.

# How Deuce uses it

- Every service inherits from `services/pom.xml`: `quarkus-rest`, `quarkus-smallrye-health` (`/q/health`), `quarkus-arc`; tests with `quarkus-junit` and REST Assured.
- Each service sets its port in `application.properties` (`quarkus.http.port`); tests use a random port.
- Blocking endpoints run on virtual threads with `@RunOnVirtualThread`.
- Run one service: `./mvnw -pl services/booking-service quarkus:dev`.

# Extensions by phase

| Concern | Extension |
|---|---|
| Kafka | `quarkus-messaging-kafka` |
| Postgres, write model | `quarkus-hibernate-orm`, `quarkus-jdbc-postgresql`, `quarkus-flyway` |
| Redis | `quarkus-redis-client` |
| REST between services | `quarkus-rest-client` |
| Resilience | `quarkus-smallrye-fault-tolerance` |
| Tracing | `quarkus-opentelemetry` |
| Temporal | Quarkiverse `quarkus-temporal` |
| Gateway | Vert.x HTTP Proxy |
| AI (phase 7) | Quarkus LangChain4j, Quarkus MCP Server |
