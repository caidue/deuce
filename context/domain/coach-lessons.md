---
type: Domain Concept
title: Coach lessons
description: One-hour lessons with a coach; the lesson saga with its pivot and the payouts to coach and club (coaching-service, ADR 0018).
tags: [domain, coaching, saga, pivot, payout, temporal]
status: stable
resource: ../../docs/adr/0018-coach-lessons-pivot-and-payouts.md
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T23:00:00Z"
---

# Rules

- A **coach** has a lesson price and a **court fee**. The club keeps the court fee and the coach gets the rest. A lesson keeps the price it was booked at.
- A lesson lasts one hour on a court, booked as a singles booking in the player's name. A coach teaches one lesson at a time (COACH_BOOKED).
- Statuses: PENDING (saga running), BOOKED (paid), SETTLED (coach and club paid), FAILED (with the reason).

# The lesson saga

```
reserve coach ─ hold court ─ confirm court ─ charge player ══ pivot ══ booked ─ pay coach ┐ settled
                     compensatable                                           pay club  ┘ retriable
```

- **Compensatable** steps are undone in reverse when a later step before the pivot says no: the court is cancelled and the lesson fails, which frees the coach's hour.
- The **pivot** is the charge, the last step that may say no. The court is confirmed *before* it, because a confirmation can still fail (the hold ran out). That way no refund is ever needed.
- The **retriable** steps after the pivot can be delayed but never refused. Each payout is a Temporal activity, run side by side and retried without limit with the same idempotency key (`POST /payouts` on payment-service; 503 PAYEE_UNREACHABLE means try again).
- The payouts always add up to the charge.

# Where

coaching-service (8109) runs the saga as workflow `LessonSaga` on [Temporal](../technology/temporal.md) task queue `lessons`. `POST /lessons` waits up to 20 s for BOOKED or FAILED. Contract: `contracts/openapi/coaching-service.yaml`. Compare the [doubles split payment](doubles-split-payment.md), which has no steps after its pivot that must not fail.

# In the lab

Scenarios `LESSON_COACH_UNREACHABLE` and `LESSON_DECLINED` (ADR 0019) check that the payouts add up to the charge, the court matches the lesson, nothing is undone after the pivot, and an unreachable coach does not hold up the club.

# Events (ADR 0020)

`LessonBooked.v1` (past the pivot) and `LessonFailed.v1` (with the reason) go to `coaching.events` through the outbox, in the transaction that changes the lesson; notification-service tells the player. The court booking's id is derived from the lesson (`court-of-lesson:<id>`), so a retried hold gets its own hold back.

# Cancellation (ADR 0021)

Undoing a lesson past its pivot is a new saga, not the booking saga's compensations. Its pivot comes first: only a SETTLED lesson, before it starts (LESSON_NOT_SETTLED, CANCELLATION_TOO_LATE); free until 24 hours before, later the club keeps its court fee (ADR 0022); the lesson becomes CANCELLED (the coach's hour is free) and `LessonCancelled.v1` goes out. Then, retried until done: cancel the court, refund the player at once, take the payouts back from coach and club side by side (`POST /payout-reversals`), close as REFUNDED. A job restarts the workflow for cancellations older than 30 s that are not REFUNDED.

# Late cancellation fee (ADR 0022)

Within 24 hours of the lesson the club keeps its court fee: the player gets `price − court fee` back through a partial refund (`POST /refunds` with `amountCents`, the charge becomes PARTIALLY_REFUNDED), and only the coach's payout is taken back. `cancellationFeeCents` on the lesson, `feeCents` on `LessonCancelled.v1`.
