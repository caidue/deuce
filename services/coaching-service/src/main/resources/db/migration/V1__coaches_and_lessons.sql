-- Coaches and their lessons (ADR 0018).
CREATE TABLE coach (
    id                  varchar(200) PRIMARY KEY,
    name                varchar(200) NOT NULL,
    lesson_price_cents  bigint       NOT NULL CHECK (lesson_price_cents > 0),
    court_fee_cents     bigint       NOT NULL CHECK (court_fee_cents > 0),
    CHECK (court_fee_cents < lesson_price_cents)
);

-- Two coaches, so the club has lessons from the first start.
INSERT INTO coach (id, name, lesson_price_cents, court_fee_cents) VALUES
    ('mila', 'Mila', 6000, 1500),
    ('tomas', 'Tomas', 4800, 1500);

-- A lesson keeps the price it was booked at. The split into payouts follows from price and court fee.
CREATE TABLE lesson (
    id               uuid         PRIMARY KEY,
    coach_id         varchar(200) NOT NULL REFERENCES coach (id),
    player_id        varchar(200) NOT NULL,
    court_id         varchar(200) NOT NULL,
    starts_at        timestamptz  NOT NULL,
    price_cents      bigint       NOT NULL,
    court_fee_cents  bigint       NOT NULL,
    status           varchar(16)  NOT NULL CHECK (status IN ('PENDING', 'BOOKED', 'SETTLED', 'FAILED')),
    booking_id       uuid,
    failure_reason   varchar(64),
    created_at       timestamptz  NOT NULL
);

-- A coach teaches one lesson at a time; a failed lesson frees the hour.
CREATE UNIQUE INDEX lesson_coach_hour ON lesson (coach_id, starts_at) WHERE status <> 'FAILED';
