---
type: Pattern
title: Saga telemetry
description: How saga participants report the steps they perform, so the lab and the UI can follow every saga variant the same way.
tags: [architecture, saga, telemetry, lab, kafka]
status: draft
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T21:00:00Z"
---

# Why

The UI follows sagas live and the lab measures them. Epic steps run over REST and Temporal, Anthology steps over Kafka, so the domain topics alone miss steps (an Epic charge publishes no event). Decision: ADR 0011 (`docs/adr/0011-saga-telemetry-and-the-lab.md`).

# How

1. A participant use case performs a saga step for the first time and calls its `SagaStepLog` port (`application.command.port`) with a `Report`: saga id (= booking id), step, rejected or not, reason, player and amount.
2. The adapter `adapter.out.telemetry.LabSagaStepLog` hands it to `libs/saga-telemetry` (`SagaTelemetry.record`).
3. The library registers a JTA synchronization and sends after the commit, nothing on rollback, right away without a transaction. Channel `saga-steps` → topic `lab.saga-steps`, key = saga id. Defaults come from the library's `META-INF/microprofile-config.properties` (no health check, short timeouts).
4. lab-service consumes the topic, stores each step once (by step id) in `saga_step`, and pushes it to the UI over SSE (`GET /lab/stream`). A lab run's recording (`GET /lab/runs/{id}`) is the run plus its saga's steps.

| Service | Steps |
|---|---|
| booking-service | `HOLD_SLOT`, `CONFIRM_BOOKING` (rejected: `HOLD_EXPIRED`), `FAIL_BOOKING` (compensation); after rain (ADR 0013) `RAIN_OUT`, then `MOVE_INDOORS` or `CANCEL_BOOKING` (compensation), reason `RAINED_OUT` |
| player-service | `RESERVE_QUOTA` (rejected: membership or quota reason, with the player), `RELEASE_QUOTA` (compensation) |
| payment-service | `CHARGE_SHARE` per player (rejected: `DECLINED`), `REFUND_SHARE` per refunded charge (compensation) |

Contract: `contracts/events/lab/saga-step.v1.json`.

# Rules

- Report a step only when it happened the first time; idempotent repeats report nothing. Tests check this with `SagaStepsProbe`.
- Telemetry is best effort and never fails the caller. No service acts on it, and the lab checks invariants against the services' APIs, not against telemetry.
- `lab.saga-steps` is the only topic with several producers. `kafka-init` creates it in compose, because the broker does not auto-create topics.

Related: [outbox and inbox](outbox-and-inbox.md) (the opposite trade-off, for business events), [saga variants](saga-variants.md), [visual metaphor](visual-metaphor.md).

# Version 2 (ADR 0019)

`SagaStep.v2` names the step freely (pattern `^[A-Z][A-Z_]*$`) instead of listing it in an enum: adding an enum value is a breaking change for v1 consumers (ADR 0016). The library and the lab use v2; v1 messages are valid v2. coaching-service reports the lesson saga's steps itself (`sagaType: lesson`), because the participants it calls do not know the lesson: RESERVE_COACH, HOLD_SLOT, CONFIRM_BOOKING, CHARGE_LESSON (pivot), PAY_OUT (`playerId` = payee), SETTLE_LESSON, CANCEL_BOOKING, RELEASE_COACH.
