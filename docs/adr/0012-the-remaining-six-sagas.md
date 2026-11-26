# 0012: The remaining six sagas

- Status: accepted
- Date: 2026-11-26

## Context

Phase 2 built the two opposite corners of the saga cube (ADR 0010): Epic (sync, atomic, orchestrated) and Anthology (async, eventual, choreographed). Phase 4 adds the other six, so the lab can compare all eight on the same flow (doubles split payment) and the same invariants. Every variant keeps the rules of ADR 0010: one endpoint and use case per variant behind `X-Saga-Type`, idempotent participant steps and compensations, business answers as results, and saga steps reported to the lab (ADR 0011).

The three switches, applied to our flow:

- **Communication.** Sync: participants are called over REST and the caller waits for the answer. Async: participants get messages over Kafka and answer with messages.
- **Consistency.** Atomic: the client's `POST /doubles-bookings` waits for the final outcome. Eventual: the client gets `202 PENDING` and polls.
- **Coordination.** Orchestrated: saga-orchestrator (Temporal) decides every next step. Choreographed: each participant knows the next one.

## Decision

| Variant | Comm. | Cons. | Coord. | How it runs here |
|---|---|---|---|---|
| Epic | sync | atomic | orch. | Phase 2. booking-service asks saga-orchestrator and waits; the workflow calls the participants over REST |
| **Fairy Tale** | sync | eventual | orch. | booking-service holds the slot, starts the same workflow and answers 202 at once. The workflow's hold step finds the existing hold (idempotent) |
| **Phone Tag** | sync | atomic | choreo. | A call chain: booking → player (reserve quota) → payment (charge every share) → booking (confirm). Each service calls the next over REST and waits; a refusal travels back up the chain, and each service undoes its own part on the way. The client waits for the whole chain |
| **Time Travel** | sync | eventual | choreo. | The same call chain, started in the background; the client gets 202 |
| **Fantasy Fiction** | async | atomic | orch. | The workflow sends commands over Kafka (`<participant>.commands`) and waits for the participants' reply events, which an orchestrator consumer forwards to the workflow as signals. The client waits for the outcome |
| **Horror Story** | async | atomic | choreo. | The Anthology choreography, but the client waits for the outcome. Nobody coordinates, so booking-service can only wait for events; after a short wait (`deuce.booking.horror-story-wait`, 5 s) it gives up and fails the booking to keep its all-or-nothing promise, which triggers the compensations |
| **Parallel** | async | eventual | orch. | Like Fantasy Fiction, but the client gets 202, and independent steps run in parallel: the shares are charged while the quota is being reserved |
| Anthology | async | eventual | choreo. | Phase 2 |

Shared rules:

- **Reuse participant logic.** Every variant calls the same participant use cases (hold, reserve quota, charge, confirm, and their compensations). Only the adapters that trigger them and the coordination code differ, so a comparison measures the coordination, not different business code.
- **Choreography participants** react to the saga types of their family: Anthology and Horror Story events; Phone Tag and Time Travel chain calls.
- **Commands for the async orchestrated variants** are contracts like events (`contracts/events/<participant>/<command>.v1.json`). The orchestrator has no database, so it sends them directly; Temporal retries the sending activity, and the participants' inbox makes the commands idempotent. Replies reuse the existing events (`QuotaReserved`, `PaymentsCompleted`, …).
- **Horror Story should break.** The lab measures it under slow payments: bookings everyone could have paid for fail because the wait ran out, and they cost a full round of compensations. The invariants still hold (our compensations are idempotent and a failed booking blocks late charges). That is the point the book makes: atomicity cannot be bought with an async choreography, only faked with a timeout.

**Measured (2026-11-26).** Fairy Tale and Horror Story are in. Under slow payments Horror Story answered FAILED after its 5 s wait, and the bank still charged two players afterwards, then refunded all four: the client's answer was wrong for 1.5 s and the invariants only held because the compensations are idempotent. The lab now checks this from the saga steps ("the client's answer stays true").

Order of implementation, cheapest first: Fairy Tale and Horror Story (reuse existing parts), Phone Tag and Time Travel (the call chain), Fantasy Fiction and Parallel (commands and signals).

## Consequences

- All eight variants run against the same participants, the same failure suite and the same lab metrics.
- The participants gain inbound adapters (chain endpoints, command consumers) but no new business rules.
- The call chain makes booking-service call itself back through two other services while its client waits. That deadlock-prone shape is the lesson of Phone Tag, so the chain must never hold a database transaction across a call.
- The async orchestrated variants couple saga-orchestrator to Kafka as well as Temporal.
