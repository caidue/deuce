# Horror Story

**async · atomic · choreographed** (the client waits for the outcome)

## How it runs here

The Anthology choreography, but booking-service's client waits. Nobody coordinates, so booking-service can only watch its own booking; after `deuce.booking.horror-story-wait` (5 s) it gives up and fails the booking, which starts every compensation.

Code: `BookDoublesHorrorStoryUseCase`, `DoublesReading`, `DoublesFailing`, the choreography consumers (`ChoreographedSagas`).

## Measured (lab, median of three)

| Everyone pays | Payment declined | Slow payments (1.5 s per charge) | Link orchestrator → bank cut for 4 s |
|---|---|---|---|
| 1.5 s | 1.7 s (window 530 ms) | **5.1 s, FAILED (TIMED_OUT), the answer was false in 3 of 3 runs** | 1.9 s |

Under load (Gatling, `load/`, end to end until the saga ended): p50 1.7 s / p95 2.1 s at 4 bookings per second, p50 1.8 s / p95 2.0 s at 10 per second; every booking confirmed.

## What it teaches

The anti-pattern, and it breaks here as the book predicts. With slow payments the wait runs out and the client hears FAILED, then the bank still charges two players (their charges were in flight) and refunds all four 1.5 s later. Bookings everyone could pay for fail, each costs a full round of compensations, and the client's answer is wrong for over a second. The invariants only hold because every compensation is idempotent and a failed booking blocks late charges.

**Fits:** Never on purpose. It is what an async choreography turns into when a caller demands atomicity.
