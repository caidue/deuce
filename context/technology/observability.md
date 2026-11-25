---
type: Technology
title: Observability
description: OpenTelemetry traces, metrics and logs collected into the grafana/otel-lgtm all-in-one stack.
tags: [technology, observability, opentelemetry, grafana]
status: stable
resource: http://localhost:3000
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T15:30:00Z"
---

# Setup

`grafana/otel-lgtm` bundles an OpenTelemetry collector, Tempo (traces), Loki (logs), Prometheus (metrics) and Grafana. OTLP on 4317 (gRPC) and 4318 (HTTP), Grafana on 3000.

# Use in Deuce

From phase 1, every service exports traces, metrics and logs via OpenTelemetry. Grafana is the deep-dive view next to the pixel UI. Saga metrics (latency, inconsistency window, compensations) feed the lab in phase 3.
