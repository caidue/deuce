# 0018: Coach lessons, a pivot and retried payouts

- Status: accepted
- Date: 2026-11-26

## Context

Phase 5 lists coach lessons with multi-party payouts (`coaching-service`, docs/PLAN.md §3). A player books a one-hour lesson with a coach on a court and pays the lesson's price. The club keeps a court fee and the coach gets the rest. This saga differs from the doubles booking: after the money is taken, there are steps that must not be undone. Coach and club must be paid, even if the payment provider cannot reach one of them for a while. In the saga literature this is the split into **compensatable** steps, a **pivot**, and **retriable** steps. The pivot is the go/no-go step; after it, the steps can only be delayed, never refused.

## Options

**Where the saga runs**

1. In saga-orchestrator, as a ninth workflow next to the doubles variants. That keeps Temporal in one place, but the orchestrator is the lab of the eight doubles variants, and the lesson process belongs to coaching.
2. **In coaching-service, with its own Temporal worker** (task queue `lessons`). The service that owns the process orchestrates it.
3. Hand-written in coaching-service, with a status table and a recovery job. Durable execution is a mechanism, and CLAUDE.md asks for an established library for it.

**Order of the steps**

- Charge, then confirm the court, as Epic does. But a confirmation can still fail when the hold ran out, and then the money must be refunded: a backward step after the pivot.
- **Confirm the court first, then charge.** A confirmed court can still be cancelled, so the charge becomes the last step that may say no. Nothing after it is ever undone, and the saga needs no refund.

**Payouts**

- As Kafka events that payment-service works off by itself. That is decoupled, but it needs its own retry worker and a reply event, and nothing that Temporal does not already give.
- **As Temporal activities against a new payout API in payment-service.** They are retried with backoff and without limit, with the same idempotency key each time.

## Decision

Option 2, confirm before charge, payouts as activities.

- **The saga** (`application.saga.LessonSaga`, plain Java, run by `LessonWorkflowImpl`). The coach's hour is reserved first, under the coach's row lock (COACH_BOOKED 409, unique index as the safety net). Then:
  1. hold the court;
  2. confirm the court;
  3. **charge the player (the pivot)**;
  4. mark the lesson booked;
  5. pay coach and club;
  6. mark it settled.

  If a step before the pivot says no, the court is cancelled and the lesson fails, which frees the hour. Failure reasons are SLOT_BOOKED, HOLD_EXPIRED, PAYMENT_DECLINED, RAINING and other booking-service problem types.
- **Payouts.** `Lesson.payouts()` splits the price into `coach:<id>` (price − court fee) and `club` (court fee); they always add up to the price. Each payout is its own activity, run side by side (`Async.procedure`), so an unreachable coach does not hold up the club. payment-service's `POST /payouts` is idempotent per key (`lesson:<id>:<payee>`). It is never declined; a payee the provider cannot reach answers 503 PAYEE_UNREACHABLE and Temporal tries again (1 s doubling to 30 s). The lab and tests can make payees unreachable with `unreachablePayees` in `PUT /psp/faults`.
- **The client** waits up to `deuce.coaching.lesson-wait` (20 s) until the lesson is past the pivot (BOOKED) or FAILED, reading its own database. It gets PENDING after that, and the saga goes on. The status is SETTLED once every payout is made.
- **The court** is a singles booking in the player's name. booking-service's singles API is now in `contracts/openapi/booking-service.yaml`, served by the hand-written resource as the doubles API is. Repeated confirmations and cancellations answer INVALID_STATE, so the client reads the booking back and counts its own earlier success as done.
- **Contracts and ports.** `contracts/openapi/coaching-service.yaml` defines the API, served on port 8109 and through the gateway at `/coaches` and `/lessons`. Pacts cover coaching → booking-service (singles) and coaching → payment-service (charge, payout). Two coaches (`mila`, `tomas`) are seeded; `PUT /coaches/{id}` changes prices, and booked lessons keep theirs.

## Consequences

- `LessonSystemTest` checks three cases against the real services:
  - the charge equals the sum of the payouts;
  - a declined player gets no lesson, and the court and the coach's hour are free again with no refund needed;
  - with the coach unreachable, the lesson stays BOOKED and the club is paid; once the coach is reachable again, the lesson is SETTLED.
- Temporal now runs in two services, each with its own task queue in the namespace `deuce`.
- The singles hold has no idempotency key (closed by ADR 0020: a client-chosen booking id). If coaching-service crashes after booking-service has held the court but before the booking is recorded, the retried hold finds its own hold (SLOT_HELD) and the lesson fails. The orphaned hold expires by itself. An idempotent hold (as `/internal/doubles-bookings` has) would close this gap.
- A player cannot cancel a lesson yet; that would need a refund and taking the payouts back, a saga of its own (ADR 0021).
- coaching-service publishes no events yet, so notifications about lessons are missing (closed by ADR 0020).
