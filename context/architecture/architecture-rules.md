---
type: Fitness Function
title: Architecture rules
description: Architecture rules that the Gradle build enforces automatically on every service.
tags: [architecture, archunit, gradle, fitness-function]
status: stable
resource: ../../libs/test-support/src/main/java/io/github/caidue/deuce/testsupport/DeuceArchitectureRules.java
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T15:30:00Z"
---

# Rules

| Rule | Enforced by | Why |
|---|---|---|
| A service must not depend on another service module | Gradle task `verifyServiceIsolation` (part of `check`), in `buildSrc/src/main/kotlin/deuce.spring-service.gradle.kts` | Services communicate only via REST, Kafka or Temporal |
| `domain` packages must not use Spring, JPA, Kafka, Temporal or Redisson | ArchUnit `DOMAIN_IS_FRAMEWORK_FREE` | Domain logic stays testable without infrastructure |
| Layers: `api` → `application` → `domain` ← `infrastructure` | ArchUnit `LAYERS` | Inbound and outbound adapters do not leak into the core |
| No cycles between packages of a service | ArchUnit `NO_CYCLES` | Keeps modules separable |

Every service has an `ArchitectureTest` that runs all rules. Rules allow empty layers, so they hold from the first commit.

# Adding a rule

Add an `@ArchTest` field to `DeuceArchitectureRules`. It then applies to all services automatically.
