---
type: Technology
title: Redis
description: Redis provides short-lived slot holds, the availability cache and rate limiting.
tags: [technology, redis, cache]
status: stable
resource: ../../infra/compose/compose.yaml
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-27T07:00:00Z"
---

# Setup

Single Redis 8 instance on port 6379, no persistence configured.

# Use in Deuce

- Slot holds (booking-service, `RedisCourtHolds`): key `booking:hold:<court>:<startsAt>`, value = booking id, `SET NX PX <ttl> GET` (acquired if the reply is nil). Release is a Lua compare-and-delete, so a booking never deletes someone else's hold. A hold that is not confirmed in time expires on its own. See [booking lifecycle](../domain/booking-lifecycle.md).
- Court availability cache, invalidated by booking events.
- Rate limiting at the gateway (ADR 0014): one Bucket4j token bucket per player (`ratelimit:booking-attempts:<player>`), through a Lettuce client, because Bucket4j's Redis backend needs one. Waitlists (sorted sets, ADR 0013) use the Quarkus Redis client.
- Pool sizing: a rush of holds needs connections at once; booking-service runs 32 connections with 512 waiting (the defaults, 6 and 24, turned a burst into 500s).

In the UI, Redis is the scoreboard next to the courts ([visual metaphor](../architecture/visual-metaphor.md)).
