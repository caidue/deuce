# Anthology

**async · eventual · choreographed** (the client gets 202 PENDING and polls)

## How it runs here

Events only: booking-service holds and publishes DoublesBookingRequested; player-service reserves quota (QuotaReserved/Rejected); payment-service keeps a PaymentIntent and charges once it has the shares and the quota (PaymentsCompleted/Failed); booking-service confirms or fails, and the participants compensate on DoublesBookingFailed.

Code: `BookDoublesAnthologyUseCase`, the `*Consumer` classes in player, payment and booking, `PaymentIntent`.

## Measured (lab, median of three)

| Everyone pays | Payment declined | Slow payments (1.5 s per charge) | Link orchestrator → bank cut for 4 s |
|---|---|---|---|
| 1.5 s | 1.8 s (window 578 ms) | 7.5 s, confirmed | 1.5 s |

Under load (Gatling, `load/`, end to end until the saga ended): p50 1.9 s / p95 2.1 s at 4 bookings per second, p50 1.4 s / p95 1.9 s at 10 per second; every booking confirmed.

## What it teaches

The most decoupled variant: no service knows the whole saga, each only reacts to events. Hardest to follow (the lab's telemetry and the traces are what make it visible) and eventually consistent for real: the booking shows FAILED about half a second before the refunds and the quota release are done.

**Fits:** Many independent consumers, high scalability, and a team that can afford the observability.
