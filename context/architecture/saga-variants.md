---
type: Pattern Catalog
title: Saga variants
description: The 8 saga variants from Software Architecture The Hard Parts, as three binary dimensions, and how Deuce will implement each.
tags: [architecture, saga, patterns]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T22:00:00Z"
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
| Phone Tag | `POST /doubles-bookings/phone-tag` waits (201 or 409) | a REST call chain: booking-service holds, then calls player-service `POST /doubles-booking-chain` (reserve quota), which calls payment-service `POST /doubles-booking-chain` (charge every share), which calls booking-service's participant confirmation. A refusal travels back up; each service undoes its own part (refund, release quota, fail the booking). No transaction spans a call | `BookDoublesPhoneTagUseCase`, `DoublesChaining`, player and payment `ContinueChainUseCase`, `QuotaReserving`, `QuotaReleasing`, `Charging` |
| Time Travel | `POST /doubles-bookings/time-travel` answers 202 PENDING | the Phone Tag chain, started on the managed executor after the answer | `BookDoublesTimeTravelUseCase`, `BackgroundWork` |
| Fairy Tale | `POST /doubles-bookings/fairy-tale` answers 202 PENDING | booking-service holds (own transaction), then saga-orchestrator `POST /sagas/fairy-tale` starts the same workflow without waiting; its hold step finds the hold | `BookDoublesFairyTaleUseCase`, `StartFairyTaleSagaUseCase`, `EpicSaga` |
| Fantasy Fiction | `POST /doubles-bookings/fantasy-fiction` waits (201, 409, or 504) | booking-service holds, then saga-orchestrator `POST /sagas/fantasy-fiction` runs the Temporal workflow `AsyncSaga`: Kafka commands to `player.commands`, `payment.commands`, `booking.commands` (contracts/commands), the participants' events come back as signals (`ReplyConsumer` → `TemporalSagaSignals`); quota, then payment, then confirmation, every answer with a 60 s deadline | `BookDoublesFantasyFictionUseCase`, `application.saga.AsyncSaga`, `AsyncSagaWorkflowImpl`, `KafkaParticipantCommands`, the `*CommandConsumer` classes |
| Parallel | `POST /doubles-bookings/parallel` answers 202 PENDING | like Fantasy Fiction, but quota and payment are commanded at the same time; a refused player then costs four charges and four refunds | `BookDoublesParallelUseCase`, `AsyncSaga` |
| Horror Story | `POST /doubles-bookings/horror-story` waits (201, or 409 with the reason) | the Anthology events; booking-service polls its own booking (fresh transaction per read) and fails it with `TIMED_OUT` after `deuce.booking.horror-story-wait` (5 s) | `BookDoublesHorrorStoryUseCase`, `DoublesReading`, `DoublesFailing`, `ChoreographedSagas` |
| Anthology | `POST /doubles-bookings/anthology` answers 202 PENDING | events only: DoublesBookingRequested → QuotaReserved/Rejected → PaymentsCompleted/Failed → DoublesBookingConfirmed/Failed | `BookDoublesAnthologyUseCase`, the `*Consumer` classes in player, payment and booking, `PaymentIntent` |

How a variant is built (ADR 0010): one endpoint and use case per variant (the `X-Saga-Type` header is routed by `SagaTypeRouting`); step 1 (hold) is shared; participants offer idempotent steps over REST and react to events of their own variant only (`sagaType`).

Measured with the lab on compose (2026-11-26), slow payments (1.5 s per charge): Epic, Fairy Tale and Anthology confirm (6.3 to 7.8 s); Horror Story gives up after 5 s with `TIMED_OUT` although every player could pay, the bank still charges two players after the booking failed and refunds all four 1.5 s later (12 steps, 6 compensations, the lab's check "the client's answer stays true" fails). With a declined payment: Epic and Fairy Tale about 0.2 s with no inconsistency window, Anthology and Horror Story about 2.3 s with a window of 0.5 to 0.7 s.

# Implementation order

Phase 2: Epic and Anthology (opposite corners). Phase 4 (ADR 0012): all eight variants run. Next: the saga cube, the comparison view and benchmarks. All run the [doubles split payment](../domain/doubles-split-payment.md).
