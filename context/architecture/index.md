# Architecture

* [Service landscape](service-landscape.md) - The services, what each owns, and how they communicate
* [Saga variants](saga-variants.md) - The 8 sagas from Software Architecture: The Hard Parts and how Deuce implements them
* [Hexagonal architecture](hexagonal-architecture.md) - Ports and adapters inside each service, one use case per endpoint
* [CQRS](cqrs.md) - Separate write and read models on the same database
* [Outbox and inbox](outbox-and-inbox.md) - Events leave with the commit (Debezium) and are processed once (libs/inbox)
* [Saga telemetry](saga-telemetry.md) - Participants report saga steps to lab.saga-steps after the commit (libs/saga-telemetry)
* [Service boundaries](service-boundaries.md) - What services may share, contracts first, and how boundaries are enforced
* [Architecture rules](architecture-rules.md) - Fitness functions enforced by the build
* [System map](visual-metaphor.md) - How the lab UI's isometric map shows the components and every saga step
