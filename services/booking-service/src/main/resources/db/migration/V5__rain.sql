-- Rain (ADR 0013): a confirmed booking on an outdoor court can be rained out and wait for an indoor court.
ALTER TABLE booking DROP CONSTRAINT booking_status_check;
ALTER TABLE booking ADD CONSTRAINT booking_status_check
    CHECK (status IN ('HELD', 'CONFIRMED', 'CANCELLED', 'FAILED', 'RAINED_OUT'));
ALTER TABLE booking ADD COLUMN rained_out_at timestamptz;

CREATE INDEX booking_rained_out ON booking (rained_out_at) WHERE status = 'RAINED_OUT';
