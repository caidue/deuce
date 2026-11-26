---
type: Playbook
title: Deployment
description: How Deuce becomes container images and runs on a local Kubernetes cluster (k3d, Helm); staging later (Phase 6).
tags: [operations, deployment, containers, jib, kubernetes, helm, k3d]
status: draft
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-27T00:50:00Z"
---

# Images (ADR 0023)

- `./mvnw package -DskipTests -Dquarkus.container-image.build=true` builds `deuce/<service>:0.1.0-SNAPSHOT` for all ten services with Jib (about 1.5 minutes), into the local Docker daemon.
- Shared settings live in `services/pom.xml` as Maven properties: base `docker://eclipse-temurin:25-jre` (from the local daemon; `docker pull eclipse-temurin:25-jre` once), user 185, `-XX:MaxRAMPercentage=75`.
- A container is configured by environment variables, like the system tests' `DeuceStack`: `_PROD_QUARKUS_DATASOURCE_JDBC_URL`, `QUARKUS_REST_CLIENT_<SERVICE>_URL`, `_PROD_KAFKA_BOOTSTRAP_SERVERS`, and so on.
- Smoke test against the compose stack: `docker run -d --network host deuce/<service>:0.1.0-SNAPSHOT` for each service, then a lab run through the gateway.

# Local cluster (ADR 0024)

- `infra/k8s/k3d-up.sh` creates the k3d cluster `deuce` if it is missing, imports every image the charts name from the local Docker daemon (it pulls nothing and stops if one is missing), and installs or upgrades the releases `infra` and `app` in namespace `deuce`. From nothing it takes about 3.5 minutes.
- `http://localhost:9080` is the UI (ADR 0025); the Ingress sends the gateway's path prefixes (`ingress.gatewayPaths`, checked in CI against the gateway's routes) to the gateway. Lab runs work as with compose: `curl -XPOST localhost:9080/lab/runs -H 'Content-Type: application/json' -d '{"scenario":"RAIN","sagaType":"epic"}'`.
- `infra/k8s/deuce-infra`: Postgres, Kafka, Redis, the Temporal dev server, Debezium Connect and Toxiproxy, from the compose images. `files/postgres-init` and `files/debezium` are symlinks into `infra/compose`, so the init SQL and the connectors exist once.
- UI image: `cd frontend && npm run image` (`ng build`, then `docker build`: `jwebserver` on the JRE base, no extra download). lab-service runs without CORS in the cluster: UI and API share the origin.
- `infra/k8s/deuce`: one Deployment and Service per entry in `services:`, plus the UI (`frontend:`). `database`, `redis` and `temporal` add the connection settings; `env` gives the rest, as in `DeuceStack`. A new service is a new entry.
- After a code change: build the images, then run `k3d-up.sh` again, or `kubectl -n deuce rollout restart deploy/<service>` after `k3d image import -c deuce deuce/<service>:0.1.0-SNAPSHOT`. Gone: `k3d cluster delete deuce`.
- Look inside: `kubectl -n deuce get pods`, `kubectl -n deuce logs deploy/<service>`, `kubectl -n deuce port-forward svc/temporal 8233` for the Temporal UI.
- Pitfalls handled in the charts: a Job is created per release revision (Jobs cannot be changed), and `enableServiceLinks: false` keeps `KAFKA_PORT=tcp://…` and similar variables out of the pods.
- The cluster uses about 7.5 GiB: Connect 1.2 GB, Kafka 0.7 GB, each service 190 to 360 MB.

# Next

Staging on the home server with k3s and Argo CD: operators or managed services for the infrastructure, Secrets, an image registry, nginx for the UI (docs/PLAN.md, Phase 6).
