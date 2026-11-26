# Time Travel

**sync · eventual · choreographed** (the client gets 202 PENDING and polls)

## How it runs here

The Phone Tag call chain, started on Quarkus' managed executor after booking-service answered 202 PENDING.

Code: `BookDoublesTimeTravelUseCase`, `BackgroundWork`, `DoublesChaining`.

## Measured (lab, median of three)

| Everyone pays | Payment declined | Slow payments (1.5 s per charge) | Link orchestrator → bank cut for 4 s |
|---|---|---|---|
| 55 ms | 71 ms (window 0) | 6.1 s, confirmed | 47 ms |

Under load (Gatling, `load/`, end to end until the saga ended): p50 108 ms / p95 112 ms at 4 bookings per second, p50 106 ms / p95 108 ms at 10 per second; every booking confirmed.

## What it teaches

As fast as Phone Tag and the client is free at once. The chain runs in booking-service's memory, though: if booking-service stops mid-chain, nothing resumes it (Temporal would). The same error handling caveats as Phone Tag.

**Fits:** Simple pipelines where losing an in-flight request on a crash is acceptable.
