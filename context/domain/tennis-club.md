---
type: Domain Overview
title: Tennis club
description: The business Deuce models, a tennis and padel club with courts, members, bookings and payments.
tags: [domain, overview]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T19:30:00Z"
---

# Tennis club

A club rents courts by time slot to its members. Real products in this market are court booking platforms for tennis and padel clubs.

# Why this domain

Every technology in Deuce solves a real problem here:

| Problem | Mechanism |
|---|---|
| Popular slots (Sunday 10:00) are contested by many players at once | Short-lived slot holds in [Redis](../technology/redis.md) |
| A doubles booking needs four people to pay | [Doubles split payment](doubles-split-payment.md) saga with compensations |
| Booking changes must reach other services reliably | Transactional outbox with [Debezium](../technology/debezium.md) and [Kafka](../technology/kafka.md) |
| Rain cancels all outdoor bookings at once | Kafka fan-out and mass compensation (phase 5) |

# Capabilities by phase

- Phase 1: single-player court booking with slot hold
- Phase 2: doubles split payment
- Phase 5: rain cancellation, rush hour, [tournaments](tournaments.md) and [coach lessons](coach-lessons.md)

Owning services are listed in the [service landscape](../architecture/service-landscape.md). Terms are defined in the [glossary](glossary.md).
