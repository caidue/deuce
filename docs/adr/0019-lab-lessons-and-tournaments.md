# 0019: Lessons and tournaments in the lab and the UI

- Status: accepted
- Date: 2026-11-26

## Context

The lab plays scenarios against the real services and the UI shows them, but only for doubles bookings. Lessons (ADR 0018) and tournaments (ADR 0017) had system tests and nothing to watch. The lab follows a saga through the steps its participants report on `lab.saga-steps` (ADR 0011). That raises two problems:

- **The lesson saga has no reporter.** booking-service's singles API and payment-service do not know the lesson.
- **The step names cannot grow.** `saga-step.v1` lists them in an enum. The schema registry (ADR 0016) rejects a new value, because a consumer built from v1 could not read it. It rightly found exactly that change in the rain commit.

A tournament's entries are not a saga at all. What there is to see is the entry list changing.

## Options

**Telemetry**

1. Add the lesson steps to v1's enum. That repeats the break the registry is there to stop.
2. **`saga-step.v2` with `step` as a name (pattern `^[A-Z][A-Z_]*$`) instead of an enum.** A new saga is then no schema change. The price is that consumers must show steps they do not know.
3. A separate lesson telemetry topic. That is a second stream and a second consumer for the same idea.

**Who reports the lesson's steps**

- The participants, as in the doubles sagas. But they do not know the lesson, and teaching them would couple booking- and payment-service to coaching.
- **coaching-service, which orchestrates the lesson,** reporting each step once it is done.

**The tournament's live view**

- Saga-step-like events per entry: but nothing on the board would be a saga step.
- **A `board` event on the lab's live stream:** after every answer, the lab reads the entry list (served from Redis) and pushes it.

## Decision

Option 2. coaching-service reports the lesson's steps, and the lab streams the board.

- **`contracts/events/lab/saga-step.v2.json`** is v1 without the step enum, with the known names in the description. The telemetry library and lab-service use v2. v1 messages are valid v2, so the lab reads both. A new major version is how ADR 0016 wants a breaking change made. The lab is the only consumer, so the producers switched in the same release; with more consumers they would publish both versions for a while.
- **Lesson steps** (`sagaType: lesson`): RESERVE_COACH, HOLD_SLOT, CONFIRM_BOOKING, CHARGE_LESSON (the pivot), PAY_OUT (`playerId` = the payee), SETTLE_LESSON; compensations CANCEL_BOOKING and RELEASE_COACH. coaching-service reports each one after its use case is done, through `libs/saga-telemetry`.
- **Scenarios** have a kind, and lesson and tournament runs have a fixed saga type (`lesson`, `tournament`):
  - `LESSON_COACH_UNREACHABLE`: the payment provider cannot reach `coach:mila` until 6 s after the lesson is booked.
  - `LESSON_DECLINED`: the player's card is declined.
  - `TOURNAMENT_ENTRIES`: 16 members with ratings 1100 to 1775 enter a draw of 8 at once, then the top seed withdraws.
- **Checks.**
  - Lessons:
    - the payouts add up to the charge (or nobody paid and nobody was paid out);
    - the court matches the lesson;
    - nothing is undone after the pivot;
    - with the unreachable coach, the club is not held up.
  - Tournaments:
    - the best ratings are in the draw;
    - every entrant has one place, in rating order;
    - a withdrawal moves the first on the waitlist up.
- **Metrics.** A lesson's latency runs to its pivot, when the client gets its answer. Its window is how long the payouts came after the pivot. The comparison view stays the eight doubles variants.
- **UI.**
  - Scenarios are grouped by kind, and the saga cube is shown for doubles only.
  - A lesson plays with one player and the coach by court 1: runners from the umpire (the Temporal workflow), PIVOT at the bank, coins from the bank to the club and to the coach. An unreachable coach is greyed out with "no signal".
  - The new entry board shows draw and waitlist with + (entered), ↑ (moved up) and ↓ (pushed down). It plays one change per 650 ms beat, since 16 entries answer within a second. The Redis board in the world shows the cup's count.

## Consequences

- A new saga, or a new step, needs no telemetry schema change; the UI shows unknown names as they are. The registry keeps checking everything else.
- The lab shows the lesson as coaching-service saw it: one reporter. A step done twice after a lost Temporal completion is reported twice.
- Tournament runs are not recorded for replay: the boards travel only on the live stream, like the rush-hour gate (closed by ADR 0020: the lab records the boards).
- `LabRunSystemTest` plays both lesson scenarios and the tournament run against the real services.
