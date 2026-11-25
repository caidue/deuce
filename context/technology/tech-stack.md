---
type: Reference
title: Tech stack
description: All technologies used in Deuce with their pinned versions and where each version is defined.
tags: [technology, versions]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T15:30:00Z"
---

# Backend

Defined in `gradle/libs.versions.toml` and `buildSrc`.

| Technology | Version |
|---|---|
| Java (toolchain, auto-provisioned) | 25 LTS |
| Gradle (wrapper) | 9.9.2 |
| Spring Boot | 4.2.0 |
| Spring Cloud (gateway) | 2026.0.0 |
| ArchUnit | 1.5.1 |

Planned for later phases: Temporal Java SDK 1.41, Resilience4j 2.4 (`resilience4j-spring-boot4`), Redisson 4.8, Testcontainers 2.0.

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

Postgres 19 exists, but 18 is used until Debezium support for 19 is confirmed.

# Frontend

Defined in `frontend/package.json`. Node 24 (`frontend/.nvmrc`; Angular 22 needs at least 22.22 or 24.15).

| Package | Version |
|---|---|
| Angular | 22.3 |
| Phaser | 4.2.1 |
| Vitest | 5 |
