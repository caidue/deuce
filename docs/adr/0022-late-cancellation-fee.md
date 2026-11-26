# 0022: A court fee for late lesson cancellations

- Status: accepted
- Date: 2026-11-26

## Context

ADR 0021 refused every cancellation within 24 hours of a lesson. That is too strict for the player and too generous for the club. A player who cannot come should be able to cancel up to the start. But the court was blocked for them, and the club can rarely let it again at short notice.

## Options

1. **Refuse late cancellations** (as before). That is simple, but the player gets nothing back and the coach has a free hour they are paid for anyway.
2. **Late cancellations cost a fee: the club keeps its court fee.** The player gets the rest back, and the coach gives their payout back.
3. **A percentage fee split between coach and club.** That is fairer to the coach, but every payout would need a partial reversal, which is more money movement for the same lesson.

## Decision

Option 2.

- **The rule** (in `Lesson.cancel`, still the cancellation's pivot):
  - free until 24 hours before the lesson;
  - from then until it starts, the fee is the court fee;
  - once it has started, the cancellation is refused (CANCELLATION_TOO_LATE).

  The lesson remembers the fee (`cancellationFeeCents`).
- **What goes back:** the player gets `price − fee`, through a **partial refund**. payment-service's `POST /refunds` takes an optional `amountCents`; the charge becomes PARTIALLY_REFUNDED with `refundedCents`, and a charge is refunded once, fully or in part. Only the coach's payout is taken back; the club's stays. With a coach share of price − court fee, what is taken back equals what is refunded, so the club neither gains nor loses beyond its fee.
- **Contracts:**
  - `LessonCancelled.v1` gains an optional `feeCents` (a new field, which FORWARD compatibility allows);
  - `Charge` gains `refundedCents`, and `Lesson` gains `cancellationFeeCents`;
  - the notification mentions the fee.
- **Lab and tests:**
  - Scenario `LESSON_CANCELLED_LATE` books a lesson 2 to 23 hours ahead and cancels it. It checks that "the club keeps its court fee, the rest went back" and that "only the coach gives the payout back".
  - `LessonSystemTest` checks the same against the real services: PARTIALLY_REFUNDED with 4500 refunded, the club's payout PAID, the coach's REVERSED.

## Consequences

- Every end state still adds up: charged − refunded = paid out − taken back.
- The coach loses the lesson's income when a player cancels late. A share of the fee for the coach would mean partial payout reversals.
- The 24 hours are a constant in the domain, not configuration.
