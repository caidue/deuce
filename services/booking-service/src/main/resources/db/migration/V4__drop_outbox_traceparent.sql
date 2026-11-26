-- Debezium's own tracing replaces the hand-made trace column (ADR 0009, update 2026-11-26): the outbox extension
-- writes tracingspancontext, the event router continues the trace from it and sets the traceparent header.
ALTER TABLE outbox_event DROP COLUMN traceparent;
