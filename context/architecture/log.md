# Directory Update Log

## 2026-11-25

**Added** service boundaries (ADR 0008): no shared kernel or shared service, allowlisted technical libraries incl. `libs/inbox`, contract-first schemas with per-service generated classes, Pact. **Updated** service landscape.

**Updated** service landscape for Quarkus 3.33 LTS.

**Added** hexagonal architecture and CQRS. **Rewrote** architecture rules for the hexagon, one use case per endpoint and CQRS (ArchUnit + Maven Enforcer). **Updated** service landscape for Quarkus.

**Created** service landscape, saga variants, architecture rules and visual metaphor. Services exist as skeletons only.
