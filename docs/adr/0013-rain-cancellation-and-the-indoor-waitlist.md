# 0013: Rain cancellation and the indoor waitlist

- Status: accepted
- Date: 2026-11-27

## Context

Phase 5 adds the case where one event hits many bookings at once (docs/PLAN.md §4): rain makes every outdoor court unplayable for a while. The confirmed bookings on outdoor courts in that window need a court indoors, which is scarce (one indoor court), or their money and quota back. Sagas so far handled one booking each. Here one event fans out into many compensations, and the scarce indoor courts must go to players in a fair order, even if several booking-service instances handle the rain.

## Options

1. **Cancel everything right away.** Simple; nobody gets an indoor court.
2. **Move in memory.** On the rain event, sort the affected bookings and move as many as fit. Fair only within one instance and one moment; a court that frees up a minute later goes to nobody.
3. **A waitlist in Redis.** Rained-out bookings join a sorted set per slot. A worker moves bookings to free indoor courts in waitlist order whenever there is room, and cancels what is still waiting after a deadline.

## Decision

Option 3.

**weather-service** owns the weather. `POST /weather/rain` (a lab control: the weather is simulated) records a rain spell and publishes `RainStarted` (outbox and Debezium like every producer, ADR 0009, topic `weather.events`). It has its own database `weather`.

**booking-service** reacts in three steps:

| Step | Trigger | What happens | Event |
|---|---|---|---|
| Rain out | `RainStarted` (Kafka consumer, inbox) | every CONFIRMED booking on an outdoor court whose slot starts in the rain window becomes RAINED_OUT and joins the Redis waitlist of its slot (`ZADD`, score = when it was booked, so the earliest booking is served first) | `BookingRainedOut` |
| Move indoors | the waitlist worker (every 2 s) | for every slot with a waitlist: while an indoor court is free at that time, take the first booking (`ZPOPMIN`) and move it there; the partial unique index on confirmed slots guards against two moves to one court | `BookingMovedIndoors` |
| Cancel | the waitlist worker, once a booking waited longer than `deuce.booking.waitlist-wait` | the booking is CANCELLED with reason RAINED_OUT and leaves the waitlist | `DoublesBookingCancelled` (or `BookingCancelled` for singles) |

**Fan-out.** `DoublesBookingCancelled` is a new compensation event: payment-service refunds every captured share (`RefundBookingUseCase`), player-service releases the quota (`ReleaseQuotaUseCase`). The consumers are idempotent like all others, so a redelivered cancellation refunds nothing twice. Notification tells the players.

## Consequences

- One `RainStarted` turns into many independent compensations; the lab can measure how long the whole club takes to become consistent again.
- The indoor courts are shared fairly across booking-service instances, because the order lives in Redis, not in one instance's memory. If Redis loses the waitlist, the worker rebuilds it from the RAINED_OUT bookings before every round (the score is the booking's hold expiry, so the order survives).
- Players keep paying and keep their quota while they wait; the deadline bounds how long. A shorter deadline frees money sooner but gives indoor courts less chance to open up.
- booking-service stores the rain windows it heard of (`rain_window`) and refuses to hold an outdoor court that starts in one (409 `RAINING`), so no new booking walks into the rain it was just cancelled for.
- notification-service tells every player of a rained-out, moved or cancelled booking; each event type has its own consumer group (one use case per endpoint).
- The lab plays it as scenario `RAIN` for every saga variant (weather client from `contracts/openapi/weather-service.yaml`, pinned by a pact): another booking at the same time is made first, so it gets the indoor court, and the run's booking is cancelled and refunded. booking-service reports `RAIN_OUT`, `MOVE_INDOORS` and `CANCEL_BOOKING` as saga steps; the lab judges the saga's own answer only up to the rain and measures the inconsistency window from the cancellation.
- Moving keeps the price the players paid; an indoor court costs more, which the club absorbs (no second payment saga).
