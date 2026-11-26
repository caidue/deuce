# Directory Update Log

## 2026-11-27

**Updated** deployment and ports: the UI in the cluster at `http://localhost:9080` (ADR 0025).

**Updated** deployment: the local cluster with k3d and two Helm charts (ADR 0024); ports: 9080.

## 2026-11-26

**Added** deployment: container images with Jib (ADR 0023).

**Updated** testing: lesson and tournament runs in `LabRunSystemTest` (ADR 0019).

**Updated** ports (8108, 8109) and testing (`TournamentSystemTest`, `LessonSystemTest`).

**Updated** testing (`SchemaRegistrySystemTest`, CI job `contracts`), ports (8091) and local development (`schema-registry-init`, ADR 0016).

**Updated** testing: Pact for every contract (ADR 0015).

**Updated** testing: the lab's `RUSH_HOUR` run in `LabRunSystemTest`.

**Updated** testing (`RushHourSystemTest`) and ports (gateway routes, ADR 0014).

**Updated** testing: Gatling load benchmark (`load/`); Pact for the call chain and the saga commands.

**Updated** testing: Pact consumers and providers for lab-service.

**Updated** ports: Toxiproxy proxy 18103. The system tests run Toxiproxy too; `-DskipTests` now also skips them.

**Updated** testing: `LabRunSystemTest` and `LabRunTest`; the system tests share one landscape.

**Updated** testing: the saga suite has a hold-expiry scenario (12 s holds in the system-test stack), `OutboxRelayTest` asserts exactly once after a crash.

**Added** testing playbook. **Updated** local development (running the sagas).

## 2026-11-25

**Updated** local development: connect-init, dev mode against the compose stack, Debezium checks.

**Added** how to apply per-service database logins to an existing Postgres volume.

**Updated** local development for Maven and Quarkus dev mode.

**Created** local development playbook and port reference. Hosting (home server or VPS) is not decided yet.
