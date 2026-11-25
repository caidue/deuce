---
type: Technology
title: Redis
description: Redis provides short-lived slot holds, the availability cache and rate limiting.
tags: [technology, redis, cache]
status: stable
resource: ../../infra/compose/compose.yaml
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T21:15:00Z"
---

# Setup

Single Redis 8 instance on port 6379, no persistence configured.

# Use in Deuce

- Slot holds (booking-service, `RedisCourtHolds`): key `booking:hold:<court>:<startsAt>`, value = booking id, `SET NX PX <ttl> GET` (acquired if the reply is nil). Release is a Lua compare-and-delete, so a booking never deletes someone else's hold. A hold that is not confirmed in time expires on its own. See [booking lifecycle](../domain/booking-lifecycle.md).
- Court availability cache, invalidated by booking events.
- Rate limiting at the gateway and waitlists (sorted sets), via the Quarkus Redis client (phases 1 and 5).

In the UI, Redis is the scoreboard next to the courts ([visual metaphor](../architecture/visual-metaphor.md)).
