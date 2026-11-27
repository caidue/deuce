---
type: Design Concept
title: System map
description: How the lab UI's isometric map shows services, infrastructure and every saga step.
tags: [architecture, frontend, visualization]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-27T19:30:00Z"
---

# Mapping

The UI draws the real system, not a metaphor (ADR 0026; before it, a pixel-art club town).

| System part | On the map |
|---|---|
| lab-service as the client | White platform "players" at the front left |
| gateway | Stone box; in a rush it pulses with every answer and counts them: in, taken, 429 |
| booking-service, player-service, payment-service, notification-service | Boxes in the back row (green, blue, gold, peach), icons on top |
| saga-orchestrator, coaching-service, tournament-service | A hexagon at the front centre: whichever conducts the run |
| Temporal, Postgres, Redis | Cylinders beside the conductor or the gateway |
| weather-service | Sky box at the front right, only in the rain |
| Kafka | A floating shelf with 21 records above the services; dotted pipes down to every service that sends or reads events |
| Toxiproxy | A chip on the orchestrator-to-payment link: idle, "+400 ms each way", or "link cut" |
| REST call | Blue packet on the floor; a hollow packet brings the answer back when the caller waits |
| Kafka event or command | Amber packet up a pipe, a record filled in the log, down another pipe |
| Compensation | Violet packet and record |
| Refusal | Red answer, ✕ badge, red ring |
| State | A tag under each component: court held, quota reserved, charged 18.00 €, compensating, retrying, draw 8/8 |

The scenario and the saga switches decide what is on the map: the orchestrator and Temporal only for orchestrated sagas, REST links for synchronous ones, pipes for asynchronous ones. Flipping a switch moves components in and out.

Every animation must come from a real event. The full concept is in `docs/VISUAL_DESIGN.md`; the implementation is described in [frontend](../technology/frontend.md).

# Steps

- Epic: the players' request reaches booking-service through the gateway, booking-service hands the booking to the orchestrator, and the orchestrator calls each service in turn.
- Other orchestrated sagas: booking-service holds the court itself; then the orchestrator calls (sync) or sends commands through Kafka (async).
- Choreography: the service that acted last calls the next one (Phone Tag, Time Travel) or publishes an event it reacts to (Horror Story, Anthology).
- Rain: weather-service's event reaches booking-service through Kafka; from then on booking-service acts by itself and the rest follows its events.
- Lessons: coaching-service calls booking-service and payment-service; the charge is the pivot (◆); payouts go as coins to the club and the coach; an unreachable coach is marked red.
- The cup: each entry comes through the gateway, the row lock in Postgres decides, Redis gets the new board, and an event goes to Kafka. The entry board replaces the timeline.
- Outcomes (booked, failed, rained off, lesson booked or cancelled) travel through Kafka to notification-service.
