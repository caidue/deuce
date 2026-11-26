# Parallel

**async · eventual · orchestrated** (the client gets 202 PENDING and polls)

## How it runs here

Like Fantasy Fiction (Kafka commands, Temporal workflow `AsyncSaga`), but booking-service answers 202 at once and the orchestrator commands quota and payment at the same time, then the confirmation.

Code: `BookDoublesParallelUseCase`, `AsyncSaga` (the `parallel()` branch).

## Measured (lab, median of three)

| Everyone pays | Payment declined | Slow payments (1.5 s per charge) | Link orchestrator → bank cut for 4 s |
|---|---|---|---|
| 889 ms | 802 ms (window 0) | 6.8 s, confirmed | 511 ms |

Under load (Gatling, `load/`, end to end until the saga ended): p50 817 ms / p95 1.0 s at 4 bookings per second, p50 919 ms / p95 1.2 s at 10 per second; every booking confirmed.

## What it teaches

The fastest async variant: one round trip less than Fantasy Fiction because independent steps overlap, and the orchestrator still sees the whole saga. The price shows on refusals: a player without membership costs four charges and four refunds, because the bank charged while the quota was being checked.

**Fits:** High-throughput flows whose steps are mostly independent and cheap to compensate.
