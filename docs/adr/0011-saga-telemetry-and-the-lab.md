# 0011: Saga telemetry and the lab

- Status: accepted
- Date: 2026-11-26

## Context

Phase 3 shows sagas live in the UI and measures them: which step ran where and when, which compensations followed, how long the services disagreed, and whether the invariants held. The Epic saga talks over REST and Temporal and the Anthology saga over Kafka, so the domain topics alone do not show every step (an Epic charge produces no event). The UI needs one stream of steps that looks the same for every variant, and the lab must start runs with faults.

## Options

1. **lab-service derives steps** from the domain topics plus the Temporal history. No change in the participants, but incomplete for REST steps, different per variant, and coupled to Temporal internals.
2. **OpenTelemetry spans**: the lab reads traces from Tempo. Complete, but spans describe calls, not saga steps. Tempo is not a live stream, and sampling could drop steps.
3. **Saga step events**: every participant reports the steps it performed to one telemetry topic, through a small shared library.

## Decision

Option 3, with these rules.

**What a step is.** A participant reports a step when it performs it for the first time: `HOLD_SLOT`, `RESERVE_QUOTA`, `CHARGE_SHARE`, `CONFIRM_BOOKING` and the compensations `FAIL_BOOKING`, `RELEASE_QUOTA`, `REFUND_SHARE`. Each step has an outcome (`DONE` or `REJECTED` with a reason), optionally the player and amount, the saga id (= booking id) and the time it happened. Repeated idempotent calls report nothing. The schema is `contracts/events/lab/saga-step.v1.json`, on the topic `lab.saga-steps`.

**How it is reported.** Each service has a port `SagaStepLog` in `application.command.port`; use cases call it next to their domain events. Its adapter hands the step to `libs/saga-telemetry`. The library sends after the current transaction commits, and right away when there is none. It never fails the caller: if Kafka is down the step is logged and dropped.

**Telemetry, not business events.** Steps do not go through the outbox. Losing one only makes the picture incomplete; no service acts on them. That is why the lab checks the invariants against the services' own APIs (like `system-tests`), never from telemetry. `lab.saga-steps` is the one topic with many producers. lab-service owns it, and the infrastructure creates it.

**lab-service** (hexagon like every service, own database `lab`):
- Consumes `lab.saga-steps` and stores every step, also from sagas the lab did not start.
- Starts runs: `POST /lab/runs` with a scenario (`EVERYONE_PAYS`, `PAYMENT_DECLINED`, `NO_MEMBERSHIP`, `SLOW_PAYMENT`, `MUDDY_ROAD`, `BANK_UNREACHABLE`) and a saga type answers 202; a scheduled worker plays queued runs one at a time. It registers four fresh players, sets the PSP faults and books a random free slot through booking-service's public API (now in `contracts/openapi/booking-service.yaml`). lab-service's calls to booking-, player- and payment-service are pinned by consumer pacts that the providers verify.
- After the booking's final status it waits until the invariants hold (or 30 s pass), then until no new saga step arrived for 2 s (work in flight, such as an uncommitted charge, is invisible to the checks), checks "the client's answer stays true" from the steps (no forward step after a failure, no compensation after a confirmation), and computes the metrics: latency (request → booking-service's final step), inconsistency window (final step → last step of any participant), time until the services agree, steps, compensations, services involved.
- Streams steps, run updates and network faults to the UI over Server-Sent Events (`GET /lab/stream`). A finished run can be fetched as JSON, which is also the replay format; it includes when the run's network fault was active (`run.faults`), so a replay shows the fault next to the steps that happened meanwhile.

**Fault toggles.** PSP faults (decline players, delay) through payment-service's API. Network faults through Toxiproxy: saga-orchestrator reaches payment-service only through the proxy `orchestrator-to-payment` (compose `localhost:18103`, system tests `toxiproxy:18103`). The proxies are configuration (`infra/compose/toxiproxy/toxiproxy.json`); the lab adds latency or disables a proxy through the Toxiproxy API (`toxiproxy-java`) and reports each fault on the live stream. Scenarios `MUDDY_ROAD` (+400 ms each way) and `BANK_UNREACHABLE` (link cut for 4 s). Measured: Epic waits for the link (Temporal retries the charge; 7.9 s instead of about 1 s), Anthology does not notice (it has no such link).

## Consequences

- The UI follows every variant with the same vocabulary. Adding a variant adds no telemetry work, because the participants already report their steps.
- Every participant use case that performs a saga step gets one extra port call. The library is tiny, but it is shared, so it must stay stable (ADR 0008 allowlist).
- Telemetry can be incomplete. The UI shows what arrived, and the lab's invariant checks stay correct either way.
- First measurement (system test, payment declined): Epic 9 steps, inconsistency window 0 ms (failing the booking is its last step); Anthology 9 steps, window about 850 ms (refunds and quota release arrive after the booking shows FAILED).
- Timestamps come from different services' clocks. On one machine that is fine; across machines the inconsistency window is only as exact as the clock sync.
