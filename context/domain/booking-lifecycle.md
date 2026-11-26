---
type: Process
title: Booking lifecycle
description: How a single player holds, confirms and cancels a court slot in booking-service, and which rules apply.
tags: [domain, booking, hold, redis]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T21:30:00Z"
---

# States

```
POST /bookings ──► HELD ──confirmation before expiry──► CONFIRMED
                     │                                       │
                     ├──hold expires (Redis TTL)──► EXPIRED  │ (read model only)
                     └──cancellation──► CANCELLED ◄──cancellation
```

# Rules

- A slot is one hour on one court, starting on the full hour, inside the court's opening hours (club time Europe/Berlin), and in the future.
- **Hold**: Redis key `booking:hold:<court>:<startsAt>` = booking id, `SET NX PX <ttl>` (default 5 minutes, `deuce.booking.hold-ttl`). Only one hold per slot; a hold disappears on its own, so a crashed client never blocks a slot for long.
- **Idempotent hold** (ADR 0020): a client may choose the `bookingId`. Repeating the request with the same id answers 200 with the same hold, whatever became of the booking since; the same id for another slot or player is INVALID_STATE. coaching-service names a lesson's court after the lesson.
- **Confirm**: only while the booking still owns the Redis key and before `holdExpiresAt`. A partial unique index (one `CONFIRMED` booking per slot) is the last line of defence.
- **Cancel**: allowed for held and confirmed bookings; releases the Redis key if this booking still owns it (compare-and-delete in Lua).
- An expired hold stays `HELD` in the table; the read model shows it as `EXPIRED` and the slot as free.

# Events

`BookingHeld.v1`, `BookingConfirmed.v1`, `BookingCancelled.v1` on `booking.events` (schemas in `contracts/events/booking/`). notification-service tells the player when a court is held, and about cancellations and rain. See [outbox and inbox](../architecture/outbox-and-inbox.md).

# Errors

Problem details with a stable `type`: `UNKNOWN_COURT`, `NOT_ON_FULL_HOUR`, `OUTSIDE_OPENING_HOURS`, `SLOT_IN_PAST` (400); `SLOT_HELD`, `SLOT_BOOKED`, `HOLD_EXPIRED`, `INVALID_STATE`, `CONCURRENT_UPDATE` (409); `BOOKING_NOT_FOUND` (404).

# Courts (seeded)

`clay-1`, `clay-2` (tennis, clay, 07–22), `indoor-1` (tennis, hard, indoor, 06–23), `padel-1` (padel, 08–22).

Phase 2 turns this single-player flow into the [doubles split payment](doubles-split-payment.md) saga.

# Rain (ADR 0013)

A CONFIRMED booking on an outdoor court whose slot starts while it rains becomes RAINED_OUT and joins the indoor waitlist of its start time (Redis sorted set, earliest booking first). The waitlist worker moves it to a free indoor court at the same time (CONFIRMED again, `BookingMovedIndoors`), or, after `deuce.booking.waitlist-wait`, cancels it (CANCELLED, reason RAINED_OUT, `DoublesBookingCancelled`): payment-service refunds every share and player-service releases the quota. The players keep paying while they wait. Every booking-service instance's worker first rebuilds the waitlist from the RAINED_OUT bookings, so losing Redis loses nobody's place: the order comes from when each booking was made.

While it rains (the windows from `RainStarted`, stored in `rain_window`), outdoor courts cannot be held: `POST /bookings` and every doubles variant answer 409 `RAINING`. Indoor courts stay bookable.

notification-service tells every player when their booking is rained out, moved indoors or cancelled (and refunded).
