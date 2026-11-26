---
type: Reference
title: Ports
description: Every port used by Deuce services and infrastructure on a developer machine.
tags: [operations, ports]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-27T00:50:00Z"
---

| Port | Component |
|---|---|
| 8080 | gateway (public paths of booking, player, notification, weather, lab, tournaments, lessons; ADR 0014) |
| 8101 | booking-service |
| 8102 | player-service |
| 8103 | payment-service |
| 8104 | saga-orchestrator |
| 8105 | notification-service |
| 8106 | weather-service |
| 8107 | lab-service |
| 8108 | tournament-service |
| 8109 | coaching-service |
| 4200 | frontend dev server |
| 29092 | Kafka (host listener) |
| 5432 | Postgres |
| 6379 | Redis |
| 8083 | Kafka Connect + Debezium |
| 7233 | Temporal gRPC |
| 8233 | Temporal UI |
| 8090 | Kafka UI |
| 8091 | Schema registry (Apicurio, ADR 0016) |
| 3000 | Grafana |
| 4317 / 4318 | OTLP gRPC / HTTP |
| 8474 | Toxiproxy API |
| 18103 | Toxiproxy proxy `orchestrator-to-payment` (saga-orchestrator calls payment-service through it) |
| 9080 | k3d cluster `deuce` through the Traefik Ingress: the UI, and the API paths to the gateway (ADRs 0024, 0025) |
