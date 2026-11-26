---
type: Design Concept
title: Visual metaphor
description: How the pixel-art club town in the UI maps to services, infrastructure and messages.
tags: [architecture, frontend, visualization]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T21:00:00Z"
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
| Gateway (ADR 0014) | The club gate with a gatekeeper on the path's left end; in a rush every answer pops up there: ✓ got a court, ✗ court taken, red ! turned back; a tally below |
| Rain (ADR 0013) | Grey veil, falling drops and puddles on the courts; the players wait at the clubhouse, then go inside (indoor court) or home |

Every animation must come from a real event. The full concept is in `docs/VISUAL_DESIGN.md`; the frontend implementation is described in [frontend](../technology/frontend.md).

# Current state

The scene is driven by saga steps from lab-service (phase 3): Club (booking), Players (player-service), Kafka post office and Bank (payment) along one path, the Redis scoreboard and court 1 with the umpire (saga-orchestrator, dimmed for choreography). Epic steps are blue runners sent by the umpire; Anthology steps are yellow envelopes from the service that acted last via the post office; compensations are purple. Network faults on the road from the umpire to the bank show as mud (latency) or a fence (cut). The RAIN scenario draws rain over the club; after `RAIN_OUT` every step is drawn as choreography (envelopes), because the cancellation and its refunds follow booking-service's event whatever the saga type. Still placeholder art; crashed buildings and the cube are not there yet.

# Lessons and the cup (ADR 0019)

- A lesson: one player on court 1 and the coach beside it. The umpire stands for coaching-service's Temporal workflow and sends runners; CHARGE_LESSON flashes PIVOT at the bank; PAY_OUT sends a coin from the bank to the clubhouse (court fee) or to the coach. An unreachable coach is greyed out with a red "!" and "no signal".
- A tournament: the entry board panel (draw and waitlist, + entered, ↑ moved up, ↓ pushed down), one change per 650 ms; the Redis board in the world shows `Cup <draw>+<waitlist>`.
