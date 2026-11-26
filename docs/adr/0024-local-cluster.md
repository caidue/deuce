# 0024: A local Kubernetes cluster with two Helm charts

- Status: accepted
- Date: 2026-11-27

## Context

Phase 6 deploys Deuce to Kubernetes: first a local cluster, later the home server as staging with Argo CD (docs/PLAN.md). The services are images now (ADR 0023). The cluster also needs what compose provides: Postgres with one database and login per service, Kafka, Redis, the Temporal dev server, Debezium Connect with the outbox connectors, and Toxiproxy for the lab's network faults.

## Options

For the cluster:

1. **kind.** Kubernetes in Docker, close to upstream, but without an ingress controller or storage class of its own.
2. **k3d.** k3s in Docker. Traefik, CoreDNS and a local-path storage class come with it, `k3d image import` copies images from the local Docker daemon, and the home server will run k3s too.

For the infrastructure:

1. **Community charts** (for example Bitnami's). They need more downloads and their own images. Bitnami moved most of its images behind a subscription in 2025.
2. **Operators** (CloudNativePG, Strimzi). This is the right way for staging, but it means more downloads, CRDs and controllers, and it no longer matches compose.
3. **A small chart of our own** with the same images and init files as compose. It is dev grade: single replicas, no HA, no backups.

For the services: one Deployment and Service per service written by hand, or **one template looped over a values map**.

## Decision

- **k3d**, cluster `deuce`, one server, Traefik on host port **9080**, metrics-server off. Images come from the local Docker daemon, and nothing is pulled.
- **`infra/k8s/deuce-infra`**, our own chart (option 3). It covers:
  - Postgres as a StatefulSet. The init SQL comes from `infra/compose/postgres/init`, and the Debezium connectors from `infra/compose/debezium`, both through symlinks under `files/`, so compose and the cluster share one copy.
  - Kafka KRaft (advertised `kafka:9092`) with a topics Job.
  - Redis, the Temporal dev server (in memory) and Debezium Connect with the registration Job.
  - Toxiproxy, whose proxy list is in values.
  - Operators are the path for staging.
- **`infra/k8s/deuce`**, one template for all ten services. A values entry gives the port, and with `database`, `redis` or `temporal` the connection settings. `env` gives the rest, mirroring system-tests' `DeuceStack`. Every pod:
  - runs as uid 185 with `runAsNonRoot`, a read-only root filesystem (`/tmp` is an emptyDir), no privilege escalation and all capabilities dropped;
  - has a startup probe on `/q/health/started`, a liveness probe on `/q/health/live` and a readiness probe on `/q/health/ready`;
  - requests 100m CPU and 256 Mi memory, with a 512 Mi limit (the JVM takes 75 % of it, ADR 0023).
  - The gateway is the only way in, through an Ingress.
- **`infra/k8s/k3d-up.sh`** creates the cluster if it is missing, imports every image the rendered charts name, and installs or upgrades both releases (`infra`, `app`) in namespace `deuce`.
- **Lab settings:** booking-service waits 20 s for an indoor court (prod default: 10 min), as the local start script does, so the lab's RAIN run finishes. OpenTelemetry is off, because the cluster has no collector yet.

**Found on the way:**
- A Job cannot be changed, so an upgrade failed. Each release revision now gets its own Job (`kafka-topics-<rev>`, `connect-init-<rev>`); both scripts are safe to run again.
- Kubernetes service links put variables such as `KAFKA_PORT=tcp://…` into every pod. The Kafka image reads `KAFKA_*` variables as broker config, and Quarkus reads environment variables as config too, so `enableServiceLinks: false` is set everywhere.

**Checked:**
- `k3d-up.sh` builds the cluster from nothing in about 3.5 minutes.
- 18 lab runs through `http://localhost:9080` held every invariant. They covered all eight saga variants, Toxiproxy faults (BANK_UNREACHABLE, SLOW_PAYMENT), RAIN, RUSH_HOUR through the gateway, all four lesson scenarios and TOURNAMENT_ENTRIES.
- The cluster uses about 7.5 GiB. Connect takes 1.2 GB and Kafka 0.7 GB; each service takes 190 to 360 MB.

## Consequences

- One command brings up a cluster that behaves like compose, and the charts are the starting point for staging.
- The Temporal dev server keeps workflows in memory, so a restarted pod loses running sagas. Postgres and Kafka keep their data on local-path volumes.
- Not in the cluster yet: the frontend (it needs an nginx image), the schema registry, Kafka UI and observability (otel-lgtm). Passwords are in values, which is fine for a dev cluster; staging needs Secrets.
- Staging needs operators or managed services, Secrets, an image registry and Argo CD. That is the next step of Phase 6.
