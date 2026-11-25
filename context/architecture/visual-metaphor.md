---
type: Design Concept
title: Visual metaphor
description: How the pixel-art club town in the UI maps to services, infrastructure and messages.
tags: [architecture, frontend, visualization]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T15:30:00Z"
---

# Mapping

| System part | In the world |
|---|---|
| gateway | Club gate |
| booking-service | Clubhouse |
| player-service | Locker room |
| payment-service | Bank |
| saga-orchestrator (Temporal) | Umpire on the chair; empty chair in choreographed sagas |
| notification-service | Pigeon loft |
| weather-service | Weather station |
| Kafka | Post office, one pigeonhole per topic; letter piles = consumer lag |
| Outbox + Debezium | Outgoing-mail tray per building + mail carrier |
| Postgres | Filing cabinet inside each building |
| Redis | Scoreboard with hold countdowns |
| REST call | Blue runner; caller shows a waiting bubble |
| Kafka message | Yellow envelope |
| Compensation | Purple "undo" messenger |
| Network fault | Mud (latency) or fence (partition) on a path |

Every animation must come from a real event. The full concept is in `docs/VISUAL_DESIGN.md`; the frontend implementation is described in [frontend](../technology/frontend.md).

# Current state

Phase 0 scene shows clubhouse, Kafka post office, bank, Redis scoreboard, umpire and two courts with placeholder animations. Not yet driven by backend events.
