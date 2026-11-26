-- Tournament notices (ADR 0017) are about a tournament, not a booking: exactly one of the two is set.
ALTER TABLE notification ALTER COLUMN booking_id DROP NOT NULL;
ALTER TABLE notification ADD COLUMN tournament_id uuid;
ALTER TABLE notification ADD CONSTRAINT notification_subject CHECK (num_nonnulls(booking_id, tournament_id) = 1);
