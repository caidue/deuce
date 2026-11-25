---
type: Reference
title: Tech stack
description: All technologies used in Deuce with their pinned versions and where each version is defined.
tags: [technology, versions]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T17:15:00Z"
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

Planned for later phases: Debezium Quarkus outbox 3.7.1 (built for Quarkus 3.33), Quarkiverse `quarkus-temporal` 1.0.x (built for 3.33), Quarkus LangChain4j 1.15 and Quarkus MCP Server 2.1 (both built for 3.40; Quarkus version revisited before phase 7). Quarkus 4.0 was tried and dropped because these extensions do not support it yet (ADR 0005).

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
