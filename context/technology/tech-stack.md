---
type: Reference
title: Tech stack
description: All technologies used in Deuce with their pinned versions and where each version is defined.
tags: [technology, versions]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-27T00:10:00Z"
---

# Backend

Defined in the root `pom.xml` (see [Maven build](maven.md)); most library versions come from the Quarkus BOM.

| Technology | Version |
|---|---|
| Java (JDK must be installed) | 25 LTS |
| Maven (wrapper) | 3.9.16 |
| [Quarkus](quarkus.md) platform BOM (LTS until 2027-03) | 3.33.4.2 |
| JUnit (from the Quarkus BOM) | 6.0 |
| ArchUnit | 1.5.1 |
| Debezium Quarkus outbox (`debezium-quarkus-outbox`) | 3.7.1.Final |
| Quarkiverse `quarkus-temporal` (Temporal SDK 1.40) | 1.0.2 |
| Quarkiverse `quarkus-openapi-generator` (+ `-server`) | 2.24.0 |
| Pact JVM (consumer and provider JUnit 5) | 4.7.7 |
| jsonschema2pojo Maven plugin (event classes from `contracts/`) | 1.3.3 |
| Testcontainers (from the Quarkus BOM) | 2.0.4 |
| networknt json-schema-validator (tests: payloads against contracts) | 3.0.9 |
| AssertJ (tests) | 3.27.7 |

Quarkus extensions in use: REST + Jackson, REST Client + Jackson, Hibernate ORM, Hibernate Validator, Flyway, JDBC Postgres, Redis client, Messaging Kafka, SmallRye OpenAPI, OpenTelemetry, SmallRye Health.

Planned for later phases: Quarkus LangChain4j 1.15 and Quarkus MCP Server 2.1 (both built for 3.40; Quarkus version revisited before phase 7). Quarkus 4.0 was tried and dropped because these extensions do not support it yet (ADR 0005).

# Infrastructure

Pinned in `infra/compose/compose.yaml`.

| Image | Version |
|---|---|
| apache/kafka | 4.4.0 |
| postgres | 18.7 |
| redis | 8.8.4 |
| quay.io/debezium/connect | 3.7.1.Final |
| temporalio/temporal (CLI dev server) | 1.10.1 |
| grafana/otel-lgtm | 0.41.1 |
| kafbat/kafka-ui | v1.5.1 |
| ghcr.io/shopify/toxiproxy | 2.13.0 |
| apicurio/apicurio-registry | 3.3.5 |

Postgres 19 exists, but 18 is used until Debezium support for 19 is confirmed.

The Helm charts in `infra/k8s` use the same images (values of `deuce-infra`).

# Local cluster

Installed on the developer machine, not pinned in the repo (ADR 0024).

| Tool | Version |
|---|---|
| k3d | 5.9.0 |
| k3s (node image) | v1.35.5+k3s1 |
| Helm | 4.3.2 |

# Frontend

Defined in `frontend/package.json`. Node 24 (`frontend/.nvmrc`; Angular 22 needs at least 22.22 or 24.15).

| Package | Version |
|---|---|
| Angular | 22.3 |
| Phaser | 4.2.1 |
| Vitest | 5 |
