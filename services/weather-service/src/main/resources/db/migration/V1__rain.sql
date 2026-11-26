-- Rain spells of the simulated weather (ADR 0013).
CREATE TABLE rain_spell (
    id          uuid         PRIMARY KEY,
    starts_at   timestamptz  NOT NULL,
    ends_at     timestamptz  NOT NULL,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    CHECK (ends_at > starts_at)
);

-- Transactional outbox (ADR 0009), relayed to weather.events.
CREATE TABLE outbox_event (
    id                 uuid          PRIMARY KEY,
    aggregatetype      varchar(255)  NOT NULL,
    aggregateid        varchar(255)  NOT NULL,
    type               varchar(255)  NOT NULL,
    timestamp          timestamptz   NOT NULL,
    payload            varchar(8000),
    tracingspancontext varchar(256)
);

CREATE PUBLICATION weather_outbox FOR TABLE outbox_event;

DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_roles WHERE rolname = 'debezium') THEN
        GRANT SELECT ON outbox_event TO debezium;
    END IF;
END
$$;
