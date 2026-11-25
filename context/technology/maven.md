---
type: Technology
title: Maven build
description: The Maven multi-module build, its wrapper and the rules it enforces.
tags: [technology, maven, build]
status: stable
resource: ../../pom.xml
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T16:30:00Z"
---

# Structure

- `pom.xml` (`io.github.caidue.deuce:deuce-parent`): Quarkus BOM import, plugin versions, Maven Enforcer (Maven ≥ 3.9.6, JDK 25). Modules: `libs/test-support`, `services`.
- `services/pom.xml` (`io.github.caidue.deuce.services:services-parent`): common extensions and test stack for all services, the Quarkus Maven plugin, and the service isolation rule.
- `services/<name>/pom.xml`: only the artifact id, name and description, plus service-specific dependencies.
- Maven wrapper (`./mvnw`, `.mvn/wrapper`) pins Maven 3.9.16 (script-only wrapper, no jar).

# Rules in the build

Services have their own group id, `io.github.caidue.deuce.services`. A Maven Enforcer `bannedDependencies` rule bans that group in every service, so a service can never depend on another one, not even transitively (ADR 0002).

# Commands

- `./mvnw verify`: compile, unit and Quarkus tests, ArchUnit rules, enforcer rules
- `./mvnw -pl services/<name> quarkus:dev`: dev mode for one service
