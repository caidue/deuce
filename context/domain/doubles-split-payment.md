---
type: Business Process
title: Doubles split payment
description: Four players book one court together and each pays a share; the booking only stands if all four payments succeed.
tags: [domain, saga, booking, payment]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T12:00:00Z"
---

# Doubles split payment

The canonical flow of the Saga Lab. It is implemented in all [8 saga variants](../architecture/saga-variants.md) so they can be compared on identical business logic.

# Steps

1. booking-service holds the court slot (Redis) and creates a `PENDING` booking.
2. player-service checks membership and booking quota for all four players and reserves quota. The reservation counts until the booking fails or its slot ends.
3. payment-service charges each player their share. Each charge can fail or time out.
4. All succeeded: the booking is confirmed. Otherwise compensate in reverse: refund successful charges, release the quota, release the hold.

# Invariants

- No orphaned holds: every hold ends as a confirmed booking or is released.
- No double charges, even when messages are delivered twice.
- No missed refunds: a cancelled booking never keeps a player's money.

These invariants are what the lab measures under faults (phase 3). Today `system-tests` checks them after every run of every variant, in four scenarios: everyone pays, a payment is declined, a player may not book, and the hold runs out while the players are charged.

# In Deuce

- Price per court (clay 24 €, padel 28 €, indoor 32 €), split into four shares; the first player pays the cents that do not divide.
- Start: `POST /doubles-bookings` with `X-Saga-Type` (`epic` or `anthology`); state: `GET /doubles-bookings/{id}` (PENDING, CONFIRMED, FAILED with a reason).
- Failure reasons: `QUOTA_REJECTED`, `PAYMENT_DECLINED`, `HOLD_EXPIRED`, or the hold step's own (`SLOT_HELD`, …).
- Every step and compensation is idempotent; charges use the key `<booking>:<player>`.
- How the two implemented variants coordinate the steps: [saga variants](../architecture/saga-variants.md), ADR 0010.
