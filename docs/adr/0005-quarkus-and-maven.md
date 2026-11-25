# 0005: Quarkus and Maven for the backend

- Status: accepted
- Date: 2026-11-25

## Context

Phase 0 started on Spring Boot 4 and Gradle. The owner decided to build the backend with Quarkus and Maven instead. Quarkus also brings Dev Services (containers for tests and dev mode without setup), fast startup, a low memory footprint and native images, which help later on Kubernetes and a small home server.

## Options

1. Spring Boot 4 + Gradle (Kotlin DSL)
2. Quarkus 4.0 + Maven
3. Quarkus 3.33 LTS + Maven
4. Quarkus + Gradle

## Decision

Option 3: **Quarkus 3.33 LTS** (platform BOM 3.33.4.2, supported until March 2027) on **Java 25**, built with **Maven 3.9** through the wrapper (`./mvnw`).

Quarkus 4.0 was tried first, but most extensions we need have not caught up with it yet. Debezium's Quarkus outbox extension (3.7.1) and Quarkiverse `quarkus-temporal` (1.0.x) are built against Quarkus 3.33, and the Quarkus 4 versions of LangChain4j are still release candidates. On 3.33 LTS we can use the Debezium outbox library instead of writing our own outbox entity.

- Root `pom.xml`: Quarkus BOM, plugin versions, Maven Enforcer (Maven ≥ 3.9.6, JDK 25).
- `services/pom.xml`: parent of all services. It adds the common extensions (REST, health, ArC), the test stack (`quarkus-junit`, REST Assured, `test-support`) and the service isolation rule (ADR 0002).
- Library mapping from the original plan: Spring Kafka → Quarkus Messaging Kafka; Resilience4j → SmallRye Fault Tolerance; Spring Data Redis / Redisson → Quarkus Redis client; Spring Data JPA → Hibernate ORM; Spring Cloud Gateway → a Quarkus gateway with Vert.x HTTP Proxy; Temporal Spring starter → Quarkiverse `quarkus-temporal` 1.0.x; Spring AI → Quarkus LangChain4j + Quarkus MCP Server.
- Maven 4 is still a release candidate, so we stay on 3.9 and revisit when it is final.

## Consequences

- Tests and `quarkus:dev` start Postgres, Kafka and Redis by themselves (Dev Services), so tests need no hand-written container setup.
- Quarkus resolves CDI at build time: no runtime classpath scanning, but also no Spring-style conditional auto-configuration.
- The write side of the outbox uses `io.debezium:debezium-quarkus-outbox`: a use case fires an exported event and the extension inserts the outbox row in the same transaction. The Debezium Outbox Event Router on Kafka Connect is the relay. A build with the extension on 3.33.4.2 was checked before this decision.
- Quarkus LangChain4j 1.15 and the MCP server (phase 7) are built against Quarkus 3.40. We revisit the version (3.40 LTS or 4.x) before phase 7; `quarkus update` automates most of an upgrade.
- The CI cache switches from the Gradle action to `setup-java`'s Maven cache.
