---
type: Architecture Pattern
title: Hexagonal architecture with one use case per endpoint
description: How every Deuce service is structured as ports and adapters, with exactly one command and one use case per endpoint.
tags: [architecture, hexagonal, ports-and-adapters, use-case]
status: stable
resource: ../../docs/adr/0006-hexagonal-architecture-one-use-case-per-endpoint.md
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T16:30:00Z"
---

# Package layout

```
io.github.caidue.deuce.<service>
├── domain/                     plain Java: aggregates, value objects, domain events
├── application/
│   ├── command/                XyzCommand (record) + XyzUseCase, one pair per write endpoint
│   │   └── port/               write-side ports (repositories, holds, outbox)
│   └── query/                  XyzQuery (record) + XyzQueryHandler, one pair per read endpoint
│       ├── view/               read models returned to adapters
│       └── port/               read-side ports
└── adapter/
    ├── in/                     REST resources, Kafka consumers, Temporal activities
    └── out/                    persistence, Redis, Kafka, REST clients
```

The gateway has no domain and only adapters.

# Rules

- Dependencies point inwards: adapters → application → domain.
- The domain is plain Java. The application layer may use CDI, `@Transactional` and logging only.
- One endpoint (REST method or Kafka `@Incoming` method) calls exactly one application service.
- A use case has exactly one public method, `handle(XyzCommand)`, and the command name matches the use case name. The same applies to query handlers and queries.
- Commands and queries are records.
- Application services never call each other. Only inbound adapters call them. Inbound adapters never use ports directly.
- No package cycles: types shared between a use case and its ports go into the domain or `application.query.view`.

The use case class is its own inbound port; there is no interface per use case.

# Why

Saga steps, compensations and idempotency rules are written by hand. With one use case per endpoint, every step is a single class that can be found by name and tested alone. A multi-step flow is never a chain of use cases. It is a saga: an orchestrator or events call one use case per step. See [saga variants](saga-variants.md).

All rules are checked automatically, see [architecture rules](architecture-rules.md). Reads and writes are split, see [CQRS](cqrs.md).
