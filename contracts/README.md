# Contracts

Source of truth for everything that crosses a service boundary (ADR 0008).

| Path | What | Generated with |
|---|---|---|
| `events/<owner>/<event>.v<n>.json` | One JSON Schema per event and major version | `jsonschema2pojo-maven-plugin`, into each service's own `adapter..contract` package |
| `asyncapi.yaml` | Topics, which events they carry, headers | Documentation |
| `openapi/<service>.yaml` (phase 2) | HTTP between services | `quarkus-openapi-generator` |

Rules:

- Change the schema first, then the code. Generated classes are never committed or shared as a jar.
- Adding an optional field is fine: consumers ignore unknown fields.
- A breaking change gets a new file (`.v2.json`) and a new `eventType`; producer and consumers migrate one by one.
- The outbox `type` column, and so the Kafka `eventType` header, is `<Event>.v<n>` (e.g. `BookingHeld.v1`).
