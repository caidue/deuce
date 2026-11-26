-- Tournaments and their entries (ADR 0017). The entry list is derived: active entries ranked by rating, then by
-- sequence (entry order); the first draw_size are in the draw.
CREATE TABLE tournament (
    id                uuid         PRIMARY KEY,
    name              varchar(200) NOT NULL,
    starts_at         timestamptz  NOT NULL,
    draw_size         integer      NOT NULL CHECK (draw_size BETWEEN 2 AND 128),
    entries_close_at  timestamptz  NOT NULL,
    next_sequence     bigint       NOT NULL DEFAULT 1,
    created_at        timestamptz  NOT NULL DEFAULT now(),
    CHECK (entries_close_at <= starts_at)
);

CREATE TABLE entry (
    id             uuid         PRIMARY KEY,
    tournament_id  uuid         NOT NULL REFERENCES tournament (id),
    player_id      varchar(200) NOT NULL,
    rating         integer      NOT NULL,
    sequence       bigint       NOT NULL,
    entered_at     timestamptz  NOT NULL,
    withdrawn_at   timestamptz,
    UNIQUE (tournament_id, sequence)
);

-- A player is on a tournament's list at most once; after a withdrawal they may enter again (at the back).
CREATE UNIQUE INDEX entry_active_player ON entry (tournament_id, player_id) WHERE withdrawn_at IS NULL;

-- Transactional outbox (ADR 0009), relayed to tournament.events.
CREATE TABLE outbox_event (
    id                 uuid          PRIMARY KEY,
    aggregatetype      varchar(255)  NOT NULL,
    aggregateid        varchar(255)  NOT NULL,
    type               varchar(255)  NOT NULL,
    timestamp          timestamptz   NOT NULL,
    payload            varchar(8000),
    tracingspancontext varchar(256)
);

CREATE PUBLICATION tournament_outbox FOR TABLE outbox_event;

DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_roles WHERE rolname = 'debezium') THEN
        GRANT SELECT ON outbox_event TO debezium;
    END IF;
END
$$;
