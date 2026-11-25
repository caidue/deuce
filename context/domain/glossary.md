---
type: Glossary
title: Glossary
description: Domain terms used across Deuce services, events and the UI.
tags: [domain, glossary]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T21:15:00Z"
---

# Terms

| Term | Meaning |
|---|---|
| Court | A bookable playing surface. Outdoor (clay or hard) or indoor. |
| Slot | A court for a fixed time window, the unit that is booked. |
| Hold | A short-lived reservation of a slot while a booking is being completed. Expires automatically (Redis TTL, default 5 minutes). |
| Booking | A claim on a slot. States: `HELD`, `CONFIRMED`, `CANCELLED`; the read model shows an unconfirmed, expired hold as `EXPIRED`. See [booking lifecycle](booking-lifecycle.md). |
| Outbox / inbox | Table in the producer's database whose rows Debezium relays to Kafka / table in the consumer's database that remembers processed event ids. |
| Quota | How many open bookings a member may have at once. |
| Split payment | One booking paid in shares by several players. |
| Compensation | A step that semantically undoes an earlier saga step (refund, release hold, release quota). |
| Saga variant | One of the 8 combinations of communication, consistency and coordination. See [saga variants](../architecture/saga-variants.md). |
| PSP | Payment service provider. In Deuce a simulated one inside payment-service. |
