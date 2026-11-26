-- Late cancellations (ADR 0022): within 24 hours of the lesson the club keeps its court fee.
ALTER TABLE lesson ADD COLUMN cancellation_fee_cents bigint NOT NULL DEFAULT 0;
