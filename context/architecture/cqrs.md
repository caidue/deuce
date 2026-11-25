---
type: Architecture Pattern
title: CQRS on one database
description: Deuce separates write and read models inside each service but keeps both in the service's single Postgres database.
tags: [architecture, cqrs, postgres]
status: stable
resource: ../../docs/adr/0007-cqrs-on-one-database.md
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T16:30:00Z"
---

# Write side

Command → use case → aggregate loaded through a port in `application.command.port` → domain method → save. The persistence adapter maps aggregates to Hibernate entities. Events go into the outbox table in the same transaction ([Debezium](../technology/debezium.md)).

# Read side

Query → query handler → read port in `application.query.port` → adapter runs plain SQL against views or read tables → rows map straight into view records in `application.query.view`. No aggregates and no entities are involved.

# Same database

Both sides use the service's own database in [Postgres](../technology/postgres.md). Read tables, if any, are updated in the same transaction as the write. Reads therefore see every committed write immediately, and the only eventual consistency in Deuce is the one the sagas create on purpose.

# Enforcement

ArchUnit rules: the command side never uses query classes, and the query side never uses the domain or command classes. See [architecture rules](architecture-rules.md).
