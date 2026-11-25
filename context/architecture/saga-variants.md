---
type: Pattern Catalog
title: Saga variants
description: The 8 saga variants from Software Architecture The Hard Parts, as three binary dimensions, and how Deuce will implement each.
tags: [architecture, saga, patterns]
status: draft
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T15:30:00Z"
---

# Dimensions

| Dimension | Option A | Option B |
|---|---|---|
| Communication | Sync: REST | Async: Kafka commands and events |
| Consistency | Atomic: client waits for all-or-nothing | Eventual: `202 Accepted`, completes later |
| Coordination | Orchestrated: Temporal workflow | Choreographed: services react to each other |

Each request selects a variant with the `X-Saga-Type` header; booking-service picks the matching strategy.

# Variants

| Saga | Communication | Consistency | Coordination | Expected lesson |
|---|---|---|---|---|
| Epic | sync | atomic | orchestrated | Easy to reason about; slow and tightly coupled |
| Phone Tag | sync | atomic | choreographed | Long call chains, hard error handling |
| Fairy Tale | sync | eventual | orchestrated | Good default trade-off |
| Time Travel | sync | eventual | choreographed | Simple pipelines |
| Fantasy Fiction | async | atomic | orchestrated | Async with an atomic promise gets complex |
| Horror Story | async | atomic | choreographed | Anti-pattern; shown to break |
| Parallel | async | eventual | orchestrated | Scales well, orchestrator keeps control |
| Anthology | async | eventual | choreographed | Most scalable, hardest to follow |

# Implementation order

Phase 2: Epic and Anthology (opposite corners). Phase 4: the remaining six. All run the [doubles split payment](../domain/doubles-split-payment.md).
