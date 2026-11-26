# Fantasy Fiction

**async · atomic · orchestrated** (the client waits for the outcome)

## How it runs here

booking-service holds, then saga-orchestrator (`POST /sagas/fantasy-fiction`) runs the Temporal workflow `AsyncSaga`: it sends Kafka commands (`player.commands`, `payment.commands`, `booking.commands`) and waits for the participants' events, which an orchestrator consumer turns into workflow signals. Quota, then payment, then confirmation; the client waits.

Code: `BookDoublesFantasyFictionUseCase`, `application.saga.AsyncSaga`, `AsyncSagaWorkflowImpl`, `KafkaParticipantCommands`, `ReplyConsumer`, the `*CommandConsumer` classes.

## Measured (lab, median of three)

| Everyone pays | Payment declined | Slow payments (1.5 s per charge) | Link orchestrator → bank cut for 4 s |
|---|---|---|---|
| 1.4 s | 1.7 s (window 0) | 7.3 s, confirmed | 1.1 s: commands travel over Kafka, not the cut link |

Under load (Gatling, `load/`, end to end until the saga ended): p50 2.0 s / p95 2.3 s at 4 bookings per second, p50 2.2 s / p95 2.5 s at 10 per second; every booking confirmed.

## What it teaches

Asynchronous messaging decouples the orchestrator from the participants' availability, but the atomic promise makes the client wait for three round trips through the outbox and Debezium: the slowest variant when everyone pays. Every answer needs a deadline, and a silent participant must be compensated like a refusal.

**Fits:** Rarely; when participants must be decoupled but the caller insists on an immediate outcome.
