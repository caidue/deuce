---
type: Business Process
title: Doubles split payment
description: Four players book one court together and each pays a share; the booking only stands if all four payments succeed.
tags: [domain, saga, booking, payment]
status: draft
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T15:30:00Z"
---

# Doubles split payment

The canonical flow of the Saga Lab. It is implemented in all [8 saga variants](../architecture/saga-variants.md) so they can be compared on identical business logic.

# Steps

1. booking-service holds the court slot (Redis) and creates a `PENDING` booking.
2. player-service checks membership and booking quota for all four players and reserves quota.
3. payment-service charges each player their share. Each charge can fail or time out.
4. All succeeded: the booking is confirmed. Otherwise compensate in reverse: refund successful charges, release the quota, release the hold.

# Invariants

- No orphaned holds: every hold ends as a confirmed booking or is released.
- No double charges, even when messages are delivered twice.
- No missed refunds: a cancelled booking never keeps a player's money.

These invariants are what the lab measures under faults (phase 3).

# Status

Planned for phase 2. Not implemented yet.
