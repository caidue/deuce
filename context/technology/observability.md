---
type: Technology
title: Observability
description: OpenTelemetry traces, metrics and logs collected into the grafana/otel-lgtm all-in-one stack.
tags: [technology, observability, opentelemetry, grafana]
status: stable
resource: http://localhost:3000
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T21:15:00Z"
---

# Setup

`grafana/otel-lgtm` bundles an OpenTelemetry collector, Tempo (traces), Loki (logs), Prometheus (metrics) and Grafana. OTLP on 4317 (gRPC) and 4318 (HTTP), Grafana on 3000.

# Use in Deuce

Since phase 1, booking-service and notification-service export traces via `quarkus-opentelemetry` (OTLP to `localhost:4317`), including JDBC spans. A booking's trace runs from `POST /bookings` through Redis, the inserts and `outbox-write` to `booking.events receive` and the inbox and notification inserts in notification-service: the outbox carries the W3C `traceparent`, Debezium copies it into a Kafka header, and the Kafka connector continues the trace. The relay itself has no span yet (OpenTelemetry agent in Connect). Tests create spans but export none. Find traces in Grafana → Explore → Tempo. Metrics and logs follow. Grafana is the deep-dive view next to the pixel UI. Saga metrics (latency, inconsistency window, compensations) feed the lab in phase 3.
