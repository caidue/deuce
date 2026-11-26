---
type: Technology
title: Schema registry
description: Apicurio Registry holds every version of every contract and rejects a new version that older consumers cannot read.
tags: [technology, apicurio, contracts, json-schema, compatibility]
status: stable
resource: ../../infra/compose/schema-registry/register-schemas.py
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T20:00:00Z"
---

# What it does

Apicurio Registry 3.3.5 (port 8091, API `/apis/registry/v3`) is a catalogue and a compatibility gate for `contracts/` (ADR 0016). The services do not talk to it: they still produce plain JSON through the outbox and generate their classes from the files.

- **Artifacts.** One per file. Group `events.<owner>` or `commands.<participant>`, artifact = file name without `.json` (`events.booking/booking-held.v1`). OpenAPI and AsyncAPI files go into group `api`.
- **Rules (global).** `COMPATIBILITY = FORWARD_TRANSITIVE`: a consumer built from any earlier version can read the new one. `VALIDITY = FULL`: a file must be valid JSON Schema, OpenAPI or AsyncAPI.
- **Allowed:** adding fields, optional or required. **Rejected:** removing or retyping a field, adding an enum value. A breaking change is a new file (`.v2.json`) and so a new artifact.
- **Group rule `api`:** `COMPATIBILITY = BACKWARD_TRANSITIVE`, because an HTTP provider must keep serving old clients: new endpoints and optional fields pass, a removed endpoint is rejected ("Missing endpoint at …").

# Where it runs

- **Compose:** `schema-registry` stores its history in Postgres (database and login `schema_registry`, pool at most 5). `schema-registry-init` runs `infra/compose/schema-registry/register-schemas.py` on the Debezium image (for its Python). Run it again after changing a contract: `docker compose -f infra/compose/compose.yaml run --rm schema-registry-init`.
- **CI** (job `contracts`): an empty registry gets the base commit's contracts, then this commit's.
- **Tests:** `SchemaRegistrySystemTest` (system-tests) runs the script against a fresh registry and checks which edits pass.

# The script

`register-schemas.py` (standard library only; `REGISTRY_URL`, `CONTRACTS_DIR`) sets the global rules and the `api` group rule, then posts every file with `ifExists=FIND_OR_CREATE_VERSION`. An unchanged file, or a file reverted to an earlier version, finds its version; a changed file becomes a new version if the rule allows it. It prints `<group>/<artifact>: version <n>` per file, or `REJECTED` with Apicurio's causes, and exits 1 if anything was rejected.

# Pitfalls

- Apicurio's management interface is on port 9000 at `/health/ready` (not `/q/health`).
- Its default pool keeps 20 to 100 connections; compose caps it at 5 because every pool shares Postgres' `max_connections` (ADR 0014).
- BACKWARD rejects even a new optional field for an open schema (the field could already have existed with another type); that is why the rule is FORWARD.
- The registry found that `saga-step.v1` gained three enum values in place (commit 92027bf). It was harmless, because the only consumer changed in the same commit, but it would be rejected now.
