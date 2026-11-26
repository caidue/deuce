-- Lesson cancellations (ADR 0021): a cancelled lesson frees the coach's hour; REFUNDED once all money went back.
ALTER TABLE lesson DROP CONSTRAINT lesson_status_check;
ALTER TABLE lesson ADD CONSTRAINT lesson_status_check
    CHECK (status IN ('PENDING', 'BOOKED', 'SETTLED', 'FAILED', 'CANCELLED', 'REFUNDED'));
ALTER TABLE lesson ADD COLUMN cancelled_at timestamptz;

DROP INDEX lesson_coach_hour;
CREATE UNIQUE INDEX lesson_coach_hour ON lesson (coach_id, starts_at) WHERE status NOT IN ('FAILED', 'CANCELLED', 'REFUNDED');
