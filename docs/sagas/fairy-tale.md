# Fairy Tale

**sync · eventual · orchestrated** (the client gets 202 PENDING and polls)

## How it runs here

booking-service holds the slot, asks saga-orchestrator to start (`POST /sagas/fairy-tale`) and answers 202 PENDING at once. The orchestrator runs the same workflow as Epic; its hold step finds the existing hold.

Code: `BookDoublesFairyTaleUseCase`, `StartFairyTaleSagaUseCase`, `EpicSaga`.

## Measured (lab, median of three)

| Everyone pays | Payment declined | Slow payments (1.5 s per charge) | Link orchestrator → bank cut for 4 s |
|---|---|---|---|
| 115 ms | 127 ms (window 0) | 6.1 s, confirmed | 7.1 s, like Epic, but the client already has its answer |

Under load (Gatling, `load/`, end to end until the saga ended): p50 417 ms / p95 425 ms at 4 bookings per second, p50 413 ms / p95 421 ms at 10 per second; every booking confirmed.

## What it teaches

Epic's simplicity without making the client wait: the outcome arrives by polling. The book calls it a good default trade-off, and here it costs nothing extra: the same workflow, the same participants.

**Fits:** Most business flows: one place to read the saga, clients that can poll.
