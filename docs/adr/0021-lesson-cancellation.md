# 0021: Cancelling a lesson, a saga with its pivot first

- Status: accepted
- Date: 2026-11-26

## Context

A player who booked a lesson (ADR 0018) should be able to cancel it. By then the lesson saga has passed its pivot: the player paid, and coach and club were paid out. Its compensations (cancel the court, release the coach) only exist for steps *before* the pivot. Nothing in it can take money back.

## Options

1. **Run the booking saga's compensations backwards, adding a refund.** That pretends the booking saga never passed its pivot. The refund and the clawbacks would be compensations of a saga that is long finished, and nothing decides whether the cancellation is allowed at all.
2. **A new saga, the cancellation, with a pivot of its own.** Undoing a completed business transaction is a new business transaction: it decides first, then carries the decision out.

**Where the pivot goes**

- At the end, after taking the payouts back. But then a coach who cannot be reached, or who has spent the money, could block the player's refund. The cancellation could even fail halfway.
- **At the start:** accept or refuse, and after that only retriable steps. Nothing after it may say no.

**Order after the pivot**

- Take the payouts back first, then refund. The player waits for the coach.
- **Refund first.** The club fronts the money and collects the coach's part whenever the bank reaches them.

## Decision

Option 2, pivot first, refund before the reversals.

- **The pivot** (`Lesson.cancel`, under the lesson's lock):
  - only a SETTLED lesson (else LESSON_NOT_SETTLED, so payouts still running cannot cross a reversal);
  - only up to 24 hours before it starts (else CANCELLATION_TOO_LATE);
  - cancelling again is fine.

  In the same transaction the lesson becomes CANCELLED (which frees the coach's hour) and `LessonCancelled.v1` goes to `coaching.events`. notification-service tells the player.
- **The saga** (`LessonCancellationSaga`, workflow `LessonCancellation`, retried without limit):
  1. cancel the court;
  2. refund the player (payment-service `POST /refunds`);
  3. take back the coach's and the club's payouts, side by side (new `POST /payout-reversals`, idempotent per key, 503 while the payee cannot be reached);
  4. close the lesson as REFUNDED.
- **`POST /lessons/{id}/cancellation`** answers REFUNDED, or CANCELLED after the wait while a payee is unreachable.
- **Recovery.** A scheduled job restarts the workflow for lessons cancelled more than 30 s ago that are not REFUNDED. That covers a crash between accepting and starting; a second start of a running or finished workflow changes nothing.
- **Telemetry:** CANCEL_LESSON (the cancellation's pivot), then CANCEL_BOOKING, REFUND_LESSON, REVERSE_PAYOUT (compensations) and CLOSE_LESSON, on the lesson's saga id, after its booking steps. The lab's check "nothing is undone after the pivot" stops at CANCEL_LESSON.
- **Lab scenario `LESSON_CANCELLED`:** the bank cannot reach the coach for 6 s during the cancellation. Its checks:
  - everyone got their money back (nothing captured, nothing paid out);
  - the court is free;
  - nothing was undone between the two pivots;
  - the player is refunded before the coach pays back.

## Consequences

- Money adds up in every end state: SETTLED (charge = payouts), FAILED (nothing moved), REFUNDED (all back).
- A payee who stays unreachable keeps the lesson CANCELLED, not REFUNDED: the club is owed money, and the lab and the API show it.
- A late cancellation (within 24 hours) is refused. A cancellation with a fee would be the next rule: refund less, keep the court fee.
