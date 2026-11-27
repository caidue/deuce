---
type: Technology
title: Temporal
description: Temporal runs the orchestrated saga variants in saga-orchestrator and the lesson saga in coaching-service as durable workflows.
tags: [technology, temporal, orchestration, saga]
status: stable
resource: http://localhost:8233
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-27T19:30:00Z"
---

# Setup

Temporal CLI dev server (`temporal server start-dev`), in-memory, namespace `deuce`. gRPC on 7233, web UI on 8233. Workflow history is lost on restart (ADR 0003).

# Use in Deuce

Orchestrated saga variants (Epic, Fairy Tale, Fantasy Fiction, Parallel) are Temporal workflows. Activities call services via REST (sync) or via Kafka (async). Compensations are explicit workflow steps written by hand.

In the UI, the orchestrator is the lavender hexagon on the system map, with Temporal beside it; Temporal shows "retrying" while a network fault holds an activity up.

# Implementation

- `io.quarkiverse.temporal:quarkus-temporal` 1.0.2 in saga-orchestrator: worker on task queue `sagas`, namespace `deuce`; Dev Services start a Temporal dev server for tests.
- Workflow `EpicSaga` (`EpicSagaWorkflowImpl`) runs the plain-Java `application.saga.EpicSaga` against activity stubs (`@TemporalActivityStub`: 10 s per attempt, retries with backoff up to 10 s, unlimited). Activities (`SagaStepActivitiesImpl`) call the participants over REST.
- Workflow id `epic-<booking id>`, conflict policy "use existing", reuse policy "reject duplicate": a repeated request joins the running saga or reads the result of the finished one.
- `TemporalSagaRunner` starts the workflow by type name and waits up to `deuce.orchestrator.epic-wait` (20 s).
- Tested on a real dev server: `EpicSagaWorkflowTest` (compensation, retry of a technical failure, no second run).

# Alternatives considered

Camunda 8 (licence restrictions for self-managed production), Axon (event-sourcing focus), a hand-rolled state machine (reinventing durability).
- coaching-service (ADR 0018): worker on task queue `lessons`, workflow `LessonSaga` (`LessonWorkflowImpl`) runs the plain-Java `application.saga.LessonSaga`. Payouts use a second activity stub (backoff up to 30 s) and run side by side (`Async.procedure` + `Promise.allOf`), so one unreachable payee does not hold up the others. `TemporalLessonRunner` only starts the workflow (`lesson-<id>`); `POST /lessons` waits on the lesson's status in its own database.
