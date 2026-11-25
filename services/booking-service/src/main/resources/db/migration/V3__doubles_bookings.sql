-- Phase 2: doubles bookings, paid in four shares and completed by a saga.

ALTER TABLE court ADD COLUMN price_cents bigint NOT NULL DEFAULT 2400 CHECK (price_cents >= 0);
UPDATE court SET price_cents = 3200 WHERE id = 'indoor-1';
UPDATE court SET price_cents = 2800 WHERE id = 'padel-1';
ALTER TABLE court ALTER COLUMN price_cents DROP DEFAULT;

ALTER TABLE booking ADD COLUMN kind varchar(16) NOT NULL DEFAULT 'SINGLE' CHECK (kind IN ('SINGLE', 'DOUBLES'));
ALTER TABLE booking ALTER COLUMN kind DROP DEFAULT;
ALTER TABLE booking ADD COLUMN price_cents bigint;
ALTER TABLE booking ADD COLUMN saga_type varchar(32);
ALTER TABLE booking ADD COLUMN failure_reason varchar(64);
ALTER TABLE booking DROP CONSTRAINT booking_status_check;
ALTER TABLE booking ADD CONSTRAINT booking_status_check CHECK (status IN ('HELD', 'CONFIRMED', 'CANCELLED', 'FAILED'));

-- All players of a booking in order; booking.player_id stays the player who booked.
CREATE TABLE booking_player (
    booking_id uuid         NOT NULL REFERENCES booking (id),
    position   integer      NOT NULL,
    player_id  varchar(255) NOT NULL,
    PRIMARY KEY (booking_id, position)
);

INSERT INTO booking_player (booking_id, position, player_id) SELECT id, 0, player_id FROM booking;
