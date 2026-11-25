---
type: Pattern Catalog
title: Saga variants
description: The 8 saga variants from Software Architecture The Hard Parts, as three binary dimensions, and how Deuce will implement each.
tags: [architecture, saga, patterns]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T00:30:00Z"
---

# Dimensions

| Dimension | Option A | Option B |
|---|---|---|
| Communication | Sync: REST | Async: Kafka commands and events |
| Consistency | Atomic: client waits for all-or-nothing | Eventual: `202 Accepted`, completes later |
| Coordination | Orchestrated: Temporal workflow | Choreographed: services react to each other |

Each request selects a variant with the `X-Saga-Type` header; booking-service picks the matching strategy.

# Variants

| Saga | Communication | Consistency | Coordination | Expected lesson |
|---|---|---|---|---|
| Epic | sync | atomic | orchestrated | Easy to reason about; slow and tightly coupled |
| Phone Tag | sync | atomic | choreographed | Long call chains, hard error handling |
| Fairy Tale | sync | eventual | orchestrated | Good default trade-off |
| Time Travel | sync | eventual | choreographed | Simple pipelines |
| Fantasy Fiction | async | atomic | orchestrated | Async with an atomic promise gets complex |
| Horror Story | async | atomic | choreographed | Anti-pattern; shown to break |
| Parallel | async | eventual | orchestrated | Scales well, orchestrator keeps control |
| Anthology | async | eventual | choreographed | Most scalable, hardest to follow |

# Implemented

| Variant | Entry | Coordination | Code |
|---|---|---|---|
| Epic | `POST /doubles-bookings/epic` waits (201, 409, or 504 after 20 s) | booking-service → saga-orchestrator (REST) → Temporal workflow `EpicSaga` → activities → participants over REST | `BookDoublesEpicUseCase`, `application.saga.EpicSaga`, `EpicSagaWorkflowImpl`, `SagaStepActivitiesImpl` |
| Anthology | `POST /doubles-bookings/anthology` answers 202 PENDING | events only: DoublesBookingRequested → QuotaReserved/Rejected → PaymentsCompleted/Failed → DoublesBookingConfirmed/Failed | `BookDoublesAnthologyUseCase`, the `*Consumer` classes in player, payment and booking, `PaymentIntent` |

How a variant is built (ADR 0010): one endpoint and use case per variant (the `X-Saga-Type` header is routed by `SagaTypeRouting`); step 1 (hold) is shared; participants offer idempotent steps over REST and react to events of their own variant only (`sagaType`).

Measured so far: in the live trace an Anthology saga took about 5 s, mostly three Debezium hops; Epic answered in well under a second. Phase 3 measures properly.

# Implementation order

Phase 2: Epic and Anthology (opposite corners). Phase 4: the remaining six. All run the [doubles split payment](../domain/doubles-split-payment.md).
