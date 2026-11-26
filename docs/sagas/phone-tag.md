# Phone Tag

**sync · atomic · choreographed** (the client waits for the outcome)

## How it runs here

A REST call chain: booking-service holds and calls player-service (`/doubles-booking-chain`), which reserves quota and calls payment-service, which charges every share and calls booking-service's confirmation. Each service waits for the rest of the chain; a refusal travels back up and each service undoes its own part.

Code: `BookDoublesPhoneTagUseCase`, `DoublesChaining`, `ContinueChainUseCase` in player and payment, `QuotaReserving`, `QuotaReleasing`, `Charging`.

## Measured (lab, median of three)

| Everyone pays | Payment declined | Slow payments (1.5 s per charge) | Link orchestrator → bank cut for 4 s |
|---|---|---|---|
| 56 ms | 64 ms (window 0) | 6.1 s, confirmed | 74 ms: the chain never uses the orchestrator's link |

Under load (Gatling, `load/`, end to end until the saga ended): p50 56 ms / p95 69 ms at 4 bookings per second, p50 44 ms / p95 59 ms at 10 per second; every booking confirmed.

## What it teaches

The fastest variant here: no coordinator, no broker, every hop is one HTTP call. But every service must know the next one and its own compensation, and the error handling is the weak spot: if an answer is lost after payment-service charged, player-service releases the quota while the booking may be confirmed. The chain calls booking-service back while its own request waits, so no service may hold a transaction across a call.

**Fits:** Short, stable pipelines with few participants.
