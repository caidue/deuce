# 0016: A schema registry for the contracts

- Status: accepted
- Date: 2026-11-26

## Context

The JSON Schemas in `contracts/` are the source of truth for every event and command (ADR 0008). The rule for changing them was written down ("consumers ignore unknown fields; a breaking change gets a new versioned file"), but nothing checked it. Pact (ADR 0015) checks the fields that today's consumers use. It does not check that a new version of a schema still describes what older consumers can read, and Kafka keeps old events, so readers and writers of different versions meet.

Phase 5 of the plan names Apicurio for this.

## Options

1. **No registry.** Rely on review and Pact. That costs nothing, but a breaking edit to a `.v1` file is only caught when a test happens to touch it.
2. **Apicurio Registry as a catalogue and compatibility gate.** Apicurio holds every version of every contract and checks each new version against a rule. The services keep producing plain JSON through the outbox and keep generating their classes from `contracts/`.
3. **Apicurio with serdes.** Producers and consumers would look up schemas at runtime, and every message would carry a schema id. That would change Debezium's outbox routing and every consumer, and it gives this project nothing beyond option 2: the schemas are already in the repository.

Compatibility levels for JSON Schema, as Apicurio applies them (measured on `booking-held.v1`, which allows additional properties):

| Change | BACKWARD | FORWARD | FULL |
|---|---|---|---|
| add an optional field | rejected | accepted | rejected |
| add a required field | rejected | accepted | rejected |
| retype a field | rejected | rejected | rejected |
| remove a field | rejected | rejected | rejected |

BACKWARD rejects even a new optional field: an open schema could already have carried that field with another type.

## Decision

Option 2, Apicurio Registry 3.3.5 with the global rules **COMPATIBILITY = FORWARD_TRANSITIVE** and **VALIDITY = FULL**.

- **FORWARD** is our rule: a consumer built from any earlier version (TRANSITIVE: all of them, not only the last) can read what the new version describes. A producer may add fields. It may not remove or retype one, or add an enum value.
- **One artifact per file.** Group `events.<owner>` or `commands.<participant>`, artifact = file name (`booking-held.v1`). A breaking change goes into a new file (`booking-held.v2.json`), which is a new artifact, exactly as the contract rules already said.
- **OpenAPI and AsyncAPI** are registered too, in group `api`. They evolve the other way round: a provider must keep serving the clients of every earlier version. So the group has its own rule, **COMPATIBILITY = BACKWARD_TRANSITIVE**: new endpoints and optional fields pass, a removed endpoint does not ("Missing endpoint at …"). Pact still pins what each consumer actually uses.
- **One script** registers everything: `infra/compose/schema-registry/register-schemas.py` (Python standard library only). It sets the rules, sends every file with `ifExists=FIND_OR_CREATE_VERSION` (an unchanged file finds its version, so it is safe to run again), and exits 1 listing the causes if a file is rejected.
- **Compose:** `schema-registry` on port 8091, its history in Postgres (database and login `schema_registry`, pool at most 5), and `schema-registry-init`, which runs the script on the Debezium image (that image has Python; no extra image). After changing a contract: `docker compose -f infra/compose/compose.yaml run --rm schema-registry-init`.
- **CI** (job `contracts`): an empty registry gets the base commit's contracts, then this commit's. A breaking edit fails the build.
- **`SchemaRegistrySystemTest`** runs the same script against an empty registry: the committed contracts register (twice, unchanged); adding fields is accepted; retyping or removing a field is rejected; the same retyping in a `.v2.json` file is accepted.

**Corrected the same day.** The first version of this ADR said that Apicurio only checks OpenAPI for validity, and it applied the global FORWARD rule to the `api` group too. With the tournament and lesson APIs (ADRs 0017, 0018), every new endpoint was rejected as "Missing endpoint". The `api` group got its BACKWARD_TRANSITIVE rule, and `SchemaRegistrySystemTest` covers it.

**Found on the way.** Replaying the history through the registry rejects commit 92027bf. It added `RAIN_OUT`, `MOVE_INDOORS` and `CANCEL_BOOKING` to the `step` enum of `saga-step.v1` ("Combined type subschema not compatible at /properties/step"). That is a real break: lab-service generates a Java enum from the schema, and an older lab-service fails on an unknown value. It did no harm, because lab-service is the only consumer and changed in the same commit. The schema stays `v1`, and the CI check starts from the current state.

## Consequences

- A breaking edit to a versioned schema fails CI and the local init, with the registry's reason, before any consumer meets it.
- Adding an enum value counts as breaking. The fix is a new version, or a consumer that maps unknown values itself.
- FORWARD allows a new required field. Consumers that read old events from a topic still get them without it, so they must treat the field as optional until the old events are gone.
- The local registry keeps its history, so an edit that was registered and then reverted is found again rather than rejected. To start over, drop the `schema_registry` database.
- One more container (about 680 MB image, a small pool). The services do not depend on it at runtime.
