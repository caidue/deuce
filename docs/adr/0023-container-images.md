# 0023: Container images with Jib

- Status: accepted
- Date: 2026-11-26

## Context

Phase 6 deploys Deuce to Kubernetes: first a local cluster, then the home server as staging (docs/PLAN.md). Until now the services ran as `java -jar target/quarkus-app/quarkus-run.jar`, on the host or, in the system tests, copied into a plain JRE container. A cluster needs one image per service.

## Options

1. **A Dockerfile per service** (Quarkus generates `src/main/docker/Dockerfile.jvm`). That means ten Dockerfiles to keep alike, and a Docker build per service.
2. **Jib through the Quarkus extension** (`quarkus-container-image-jib`). It builds the image from the Maven build without a Dockerfile, in layers (dependencies apart from the application, so a code change only rebuilds a thin layer). It is configured once for all services.
3. **Native images.** They start in milliseconds and use little memory, but need GraalVM or Mandrel to build (another download, minutes per service) and reflection configuration for Temporal, Kafka and Debezium. The plan names this an experiment.

## Decision

Option 2. Native images stay an experiment for later.

- **Where:** `services/pom.xml` adds `quarkus-container-image-jib` to every service and sets, as Maven properties, what all images share:
  - `quarkus.container-image.group=deuce`, so an image is `deuce/<service>:<version>`;
  - base `docker://eclipse-temurin:25-jre`, taken from the local Docker daemon, the same JRE the system tests use;
  - user 185, not root, so Kubernetes can enforce `runAsNonRoot`;
  - `-XX:MaxRAMPercentage=75`, so the heap follows the container's memory limit.
- **Build on demand:** `./mvnw package -DskipTests -Dquarkus.container-image.build=true` builds all ten images in about 1.5 minutes. `verify` does not build images.
- **Configuration stays environment variables:** the `%prod` profile points at the compose stack, and a cluster overrides URLs and credentials through env (as `DeuceStack` already does).

**Checked:** the ten images run as uid 185 against the compose stack (host network). Lab runs through the gateway finished with every invariant holding:
- PAYMENT_DECLINED with Epic and with Anthology;
- LESSON_CANCELLED;
- TOURNAMENT_ENTRIES.

## Consequences

- An image is 390 to 475 MB, most of it the JRE. A smaller base (a jlink'ed or distroless JRE) or native images would shrink it.
- The `docker://` base needs `eclipse-temurin:25-jre` in the local daemon: `docker pull eclipse-temurin:25-jre` once, also in CI before building images.
- Images carry the project version (`0.1.0-SNAPSHOT`). Release versions and a registry come with the staging deployment.
