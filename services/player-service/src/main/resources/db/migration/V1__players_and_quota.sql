CREATE TABLE player (
    id         varchar(255) PRIMARY KEY,
    name       varchar(255) NOT NULL,
    membership varchar(16)  NOT NULL CHECK (membership IN ('MEMBER', 'GUEST', 'NONE'))
);

INSERT INTO player (id, name, membership) VALUES
    ('ana', 'Ana', 'MEMBER'), ('ben', 'Ben', 'MEMBER'), ('carla', 'Carla', 'MEMBER'), ('dan', 'Dan', 'MEMBER'),
    ('eli', 'Eli', 'MEMBER'), ('finn', 'Finn', 'GUEST'), ('gus', 'Gus', 'NONE');

-- One booking's claim on its players' quota (saga step 2). ACTIVE until the booking fails.
CREATE TABLE quota_reservation (
    booking_id uuid        PRIMARY KEY,
    status     varchar(16) NOT NULL CHECK (status IN ('ACTIVE', 'RELEASED')),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE quota_reservation_player (
    booking_id uuid         NOT NULL REFERENCES quota_reservation (booking_id),
    position   integer      NOT NULL,
    player_id  varchar(255) NOT NULL REFERENCES player (id),
    PRIMARY KEY (booking_id, position)
);

CREATE INDEX quota_reservation_player_by_player ON quota_reservation_player (player_id);

-- Transactional outbox (ADR 0009), relayed to player.events.
CREATE TABLE outbox_event (
    id                 uuid          PRIMARY KEY,
    aggregatetype      varchar(255)  NOT NULL,
    aggregateid        varchar(255)  NOT NULL,
    type               varchar(255)  NOT NULL,
    timestamp          timestamptz   NOT NULL,
    payload            varchar(8000),
    tracingspancontext varchar(256),
    traceparent        varchar(55)
);

CREATE PUBLICATION player_outbox FOR TABLE outbox_event;

DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_roles WHERE rolname = 'debezium') THEN
        GRANT SELECT ON outbox_event TO debezium;
    END IF;
END
$$;
