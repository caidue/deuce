---
type: Technology
title: Temporal
description: Temporal runs the orchestrated saga variants as durable workflows in saga-orchestrator.
tags: [technology, temporal, orchestration, saga]
status: stable
resource: http://localhost:8233
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T15:30:00Z"
---

# Setup

Temporal CLI dev server (`temporal server start-dev`), in-memory, namespace `deuce`. gRPC on 7233, web UI on 8233. Workflow history is lost on restart (ADR 0003).

# Use in Deuce

Orchestrated saga variants (Epic, Fairy Tale, Fantasy Fiction, Parallel) are Temporal workflows. Activities call services via REST (sync) or via Kafka (async). Compensations are explicit workflow steps written by hand.

In the UI, the orchestrator is the umpire on the chair.

# Alternatives considered

Camunda 8 (licence restrictions for self-managed production), Axon (event-sourcing focus), a hand-rolled state machine (reinventing durability).
