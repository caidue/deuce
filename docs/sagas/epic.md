# Epic

**sync · atomic · orchestrated** (the client waits for the outcome)

## How it runs here

booking-service calls saga-orchestrator (`POST /sagas/epic`) and waits; the Temporal workflow `EpicSaga` calls every participant over REST: hold, quota, one charge per share, confirm. Compensations run newest first.

Code: `BookDoublesEpicUseCase`, `application.saga.EpicSaga`, `EpicSagaWorkflowImpl`, `SagaStepActivitiesImpl`, the `Rest*Participant` adapters.

## Measured (lab, median of three)

| Everyone pays | Payment declined | Slow payments (1.5 s per charge) | Link orchestrator → bank cut for 4 s |
|---|---|---|---|
| 118 ms | 140 ms (window 0) | 6.1 s, confirmed | 7.1 s: Temporal retries the charge until the link is back |

Under load (Gatling, `load/`, end to end until the saga ended): p50 408 ms / p95 414 ms at 4 bookings per second, p50 406 ms / p95 410 ms at 10 per second; every booking confirmed.

## What it teaches

Easy to follow and to test (the saga is plain Java), and the client gets the truth. The price is coupling: the orchestrator knows every participant and waits on each, so one slow or unreachable service slows every booking. If the saga outlasts booking-service's wait, the client gets 504 and the atomic promise is gone.

**Fits:** Small flows where the client must know the outcome now.
