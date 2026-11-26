---
type: Playbook
title: Deployment
description: How Deuce becomes container images and, later, a Kubernetes deployment (Phase 6).
tags: [operations, deployment, containers, jib, kubernetes]
status: draft
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T23:30:00Z"
---

# Images (ADR 0023)

- `./mvnw package -DskipTests -Dquarkus.container-image.build=true` builds `deuce/<service>:0.1.0-SNAPSHOT` for all ten services with Jib (about 1.5 minutes), into the local Docker daemon.
- Shared settings live in `services/pom.xml` as Maven properties: base `docker://eclipse-temurin:25-jre` (from the local daemon; `docker pull eclipse-temurin:25-jre` once), user 185, `-XX:MaxRAMPercentage=75`.
- A container is configured by environment variables, like the system tests' `DeuceStack`: `_PROD_QUARKUS_DATASOURCE_JDBC_URL`, `QUARKUS_REST_CLIENT_<SERVICE>_URL`, `_PROD_KAFKA_BOOTSTRAP_SERVERS`, and so on.
- Smoke test against the compose stack: `docker run -d --network host deuce/<service>:0.1.0-SNAPSHOT` for each service, then a lab run through the gateway.

# Next

Helm charts and a local cluster (k3d), then staging on the home server with Argo CD (docs/PLAN.md, Phase 6).
