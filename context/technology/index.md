# Technology

* [Tech stack](tech-stack.md) - All technologies with pinned versions and where versions are defined
* [Kafka](kafka.md) - Event backbone for async sagas and fan-out
* [Postgres](postgres.md) - One database per service, logical replication for CDC
* [Redis](redis.md) - Slot holds with TTL, availability cache, rate limiting
* [Debezium](debezium.md) - Relays transactional outbox tables to Kafka
* [Temporal](temporal.md) - Durable orchestrator for orchestrated saga variants
* [Observability](observability.md) - OpenTelemetry with Grafana, Tempo, Loki and Prometheus
* [Frontend](frontend.md) - Angular shell with a Phaser world scene
