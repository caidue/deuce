---
type: Technology
title: Maven build
description: The Maven multi-module build, its wrapper and the rules it enforces.
tags: [technology, maven, build]
status: stable
resource: ../../pom.xml
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T19:00:00Z"
---

# Structure

- `pom.xml` (`io.github.caidue.deuce:deuce-parent`): Quarkus BOM import, plugin versions, Maven Enforcer (Maven ≥ 3.9.6, JDK 25). Modules: `libs/test-support`, `services`.
- `services/pom.xml` (`io.github.caidue.deuce.services:services-parent`): common extensions and test stack for all services, the Quarkus Maven plugin, and the service isolation rule.
- `libs/pom.xml` (`io.github.caidue.deuce.libs:libs-parent`): parent of all shared libraries; bans every service artifact.
- `services/<name>/pom.xml`: only the artifact id, name and description, plus service-specific dependencies.
- Maven wrapper (`./mvnw`, `.mvn/wrapper`) pins Maven 3.9.16 (script-only wrapper, no jar).

# Rules in the build

Services have their own group id, `io.github.caidue.deuce.services`, and libraries `io.github.caidue.deuce.libs`. Maven Enforcer `bannedDependencies` rules (ADR 0002, ADR 0008):

- In every service: no service artifact, not even transitively.
- In every service: libraries only from the allowlist in `services/pom.xml`, in a fixed scope (pattern `group:artifact:version:type:scope`; today only `test-support` in `test`).
- In every library: no service artifact.

# Commands

- `./mvnw verify`: compile, unit and Quarkus tests, ArchUnit rules, enforcer rules
- `./mvnw -pl services/<name> quarkus:dev`: dev mode for one service
