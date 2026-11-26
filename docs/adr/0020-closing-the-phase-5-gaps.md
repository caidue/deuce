# 0020: Closing the gaps of the lesson saga and the tournament runs

- Status: accepted
- Date: 2026-11-26

## Context

ADRs 0018 and 0019 named three gaps:

1. **booking-service's singles hold took no idempotency key.** Suppose coaching-service crashed after booking-service had held a lesson's court, but before it recorded the booking. Temporal then retried the hold, the retry found the court held (SLOT_HELD) by its own earlier hold, and the lesson failed. The orphaned hold ran out by itself.
2. **coaching-service published no events,** so nobody told the player that a lesson was booked or why it failed.
3. **Tournament runs could not be replayed.** Their entry lists travelled only on the live stream.

## Decision

1. **An idempotent singles hold.**
   - `POST /bookings` takes an optional client-chosen `bookingId`, as `/internal/doubles-bookings` already did. Booking-service holds the court under that id.
   - A repeated request with the same id answers 200 with the same hold, whatever became of the booking since. The same id for another slot or player is refused (INVALID_STATE).
   - coaching-service names a lesson's court booking `UUID.nameUUIDFromBytes("court-of-lesson:" + lessonId)`. A retried hold therefore finds its own hold.
2. **Lesson events through the outbox.**
   - `LessonBooked.v1` (past the pivot) and `LessonFailed.v1` (with the reason) go to `coaching.events`, in the transaction that changes the lesson. That uses coaching-service's outbox, a Debezium connector `coaching-outbox`, and Debezium's grant on the `coaching` database.
   - A retried step finds the lesson changed already and announces nothing twice.
   - notification-service tells the player, with one consumer and group per event type. Its notices now concern a booking, a tournament or a lesson, exactly one of them.
3. **Recorded boards.**
   - The lab stores every entry list a tournament run shows (`run_board`, JSON per change, in order). `GET /lab/runs/{id}` returns them as `boards`; the recording format stays version 1 because the field is optional.
   - The UI replays them one change per board beat and shows the result after the last one.
   - Two new bundled replays: *Lesson, coach unreachable* and *Cup: 16 enter a draw of 8*.

## Consequences

- No retry of a lesson step can fail the lesson on its own earlier work any more. The lesson saga's remaining failures are business answers.
- The lesson events are contracts: Pact between notification-service and `coaching-service-events`, the schema registry for compatibility, `LessonSystemTest` for the path through Debezium.
- Lessons still cannot be cancelled by the player (closed by ADR 0021).
