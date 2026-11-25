---
type: Technology
title: Redis
description: Redis provides short-lived slot holds, the availability cache and rate limiting.
tags: [technology, redis, cache]
status: stable
resource: ../../infra/compose/compose.yaml
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T16:30:00Z"
---

# Setup

Single Redis 8 instance on port 6379, no persistence configured.

# Use in Deuce

- Slot holds: `SET key value NX PX <ttl>`. A hold that is not confirmed in time expires on its own.
- Court availability cache, invalidated by booking events.
- Rate limiting at the gateway and waitlists (sorted sets), via the Quarkus Redis client (phases 1 and 5).

In the UI, Redis is the scoreboard next to the courts ([visual metaphor](../architecture/visual-metaphor.md)).
