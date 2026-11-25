# 0007: CQRS on one database

- Status: accepted
- Date: 2026-11-25

## Context

The UI reads a lot (free slots, booking state, saga dashboards), while writes go through aggregates and sagas. Reads and writes have different shapes. A separate read store would add another eventual-consistency window to a project whose point is to make such windows visible on purpose, in the sagas, not by accident in every screen.

## Options

1. One model for reads and writes (repositories return aggregates to the UI)
2. CQRS with a separate read database fed by events
3. CQRS on the same database: separate write and read models, one Postgres database per service

## Decision

Option 3.

- **Write side:** a command goes to its use case, which loads an aggregate through a port, calls domain methods and saves it. The persistence adapter maps aggregates to Hibernate entities.
- **Read side:** a query goes to its query handler, which reads through a read port. The adapter runs plain SQL against views or read tables in the same database and maps rows straight into view records. No aggregates, no entities.
- Read tables, if needed, are updated in the same transaction as the write, so reads stay strongly consistent.
- ArchUnit enforces the split: the command side never uses query classes, and the query side never uses the domain or command classes.

## Consequences

- Queries can be shaped for the UI without bending the aggregates, and the aggregates stay small.
- Reads see committed writes immediately, so the only eventual consistency in the system is the one the sagas create.
- Two models of the same data must be kept in sync by hand when the schema changes (Flyway migrations cover both).
- If a read ever needs its own store, the read port is the seam: only the adapter changes.
