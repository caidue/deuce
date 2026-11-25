# 0005: Quarkus and Maven for the backend

- Status: accepted
- Date: 2026-11-25

## Context

Phase 0 started on Spring Boot 4 and Gradle. The owner decided to build the backend with Quarkus and Maven instead. Quarkus also brings Dev Services (containers for tests and dev mode without setup), fast startup, a low memory footprint and native images, which help later on Kubernetes and a small home server.

## Options

1. Spring Boot 4 + Gradle (Kotlin DSL)
2. Quarkus 4 + Maven
3. Quarkus 4 + Gradle

## Decision

Option 2: **Quarkus 4.0** (platform BOM) on **Java 25**, built with **Maven 3.9** through the wrapper (`./mvnw`).

- Root `pom.xml`: Quarkus BOM, plugin versions, Maven Enforcer (Maven ≥ 3.9.6, JDK 25).
- `services/pom.xml`: parent of all services. It adds the common extensions (REST, health, ArC), the test stack (`quarkus-junit`, REST Assured, `test-support`) and the service isolation rule (ADR 0002).
- Library mapping from the original plan: Spring Kafka → Quarkus Messaging Kafka; Resilience4j → SmallRye Fault Tolerance; Spring Data Redis / Redisson → Quarkus Redis client; Spring Data JPA → Hibernate ORM; Spring Cloud Gateway → a Quarkus gateway with Vert.x HTTP Proxy; Temporal Spring starter → Quarkiverse `quarkus-temporal`; Spring AI → Quarkus LangChain4j + Quarkus MCP Server.
- Maven 4 is still a release candidate, so we stay on 3.9 and revisit when it is final.

## Consequences

- Tests and `quarkus:dev` start Postgres, Kafka and Redis by themselves (Dev Services), so tests need no hand-written container setup.
- Quarkus resolves CDI at build time: no runtime classpath scanning, but also no Spring-style conditional auto-configuration.
- Some extensions follow Quarkus majors with a delay. Debezium's Quarkus outbox extension currently targets Quarkus 3.x; if it does not support Quarkus 4 by Phase 1, the write side uses a plain outbox entity (the Debezium Outbox Event Router on Kafka Connect stays the relay).
- The CI cache switches from the Gradle action to `setup-java`'s Maven cache.
