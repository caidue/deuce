-- Courts: read by both sides (write side: opening hours; read side: listings and availability).
CREATE TABLE court (
    id        varchar(64)  PRIMARY KEY,
    name      varchar(255) NOT NULL,
    sport     varchar(16)  NOT NULL CHECK (sport IN ('TENNIS', 'PADEL')),
    surface   varchar(32)  NOT NULL,
    indoor    boolean      NOT NULL,
    opens_at  time         NOT NULL,
    closes_at time         NOT NULL,
    time_zone varchar(64)  NOT NULL,
    CHECK (opens_at < closes_at)
);

INSERT INTO court (id, name, sport, surface, indoor, opens_at, closes_at, time_zone) VALUES
    ('clay-1',   'Clay Court 1',   'TENNIS', 'CLAY', false, '07:00', '22:00', 'Europe/Berlin'),
    ('clay-2',   'Clay Court 2',   'TENNIS', 'CLAY', false, '07:00', '22:00', 'Europe/Berlin'),
    ('indoor-1', 'Indoor Court 1', 'TENNIS', 'HARD', true,  '06:00', '23:00', 'Europe/Berlin'),
    ('padel-1',  'Padel Court 1',  'PADEL',  'TURF', false, '08:00', '22:00', 'Europe/Berlin');

-- Bookings: written through the Booking aggregate, read with plain SQL (ADR 0007).
CREATE TABLE booking (
    id              uuid         PRIMARY KEY,
    court_id        varchar(64)  NOT NULL REFERENCES court (id),
    player_id       varchar(255) NOT NULL,
    starts_at       timestamptz  NOT NULL,
    status          varchar(16)  NOT NULL CHECK (status IN ('HELD', 'CONFIRMED', 'CANCELLED')),
    hold_expires_at timestamptz  NOT NULL,
    version         bigint       NOT NULL,
    created_at      timestamptz  NOT NULL DEFAULT now()
);

-- Last line of defence behind the Redis hold: a slot can be confirmed only once.
CREATE UNIQUE INDEX booking_confirmed_slot_unique ON booking (court_id, starts_at) WHERE status = 'CONFIRMED';
CREATE INDEX booking_slot ON booking (court_id, starts_at);

-- Transactional outbox, written by debezium-quarkus-outbox and read by Debezium (ADR 0004).
-- Rows are deleted right after the insert; Debezium reads the insert from the WAL.
CREATE TABLE outbox_event (
    id                 uuid          PRIMARY KEY,
    aggregatetype      varchar(255)  NOT NULL,
    aggregateid        varchar(255)  NOT NULL,
    type               varchar(255)  NOT NULL,
    timestamp          timestamptz   NOT NULL,
    payload            varchar(8000),
    tracingspancontext varchar(256)
);

-- Debezium streams only this table (connector setting publication.autocreate.mode=disabled).
CREATE PUBLICATION booking_outbox FOR TABLE outbox_event;

-- The debezium login (infra/compose/postgres/init) may read the outbox and nothing else.
DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_roles WHERE rolname = 'debezium') THEN
        GRANT SELECT ON outbox_event TO debezium;
    END IF;
END
$$;
