-- Transactional outbox (ADR 0009, ADR 0020), relayed to coaching.events.
CREATE TABLE outbox_event (
    id                 uuid          PRIMARY KEY,
    aggregatetype      varchar(255)  NOT NULL,
    aggregateid        varchar(255)  NOT NULL,
    type               varchar(255)  NOT NULL,
    timestamp          timestamptz   NOT NULL,
    payload            varchar(8000),
    tracingspancontext varchar(256)
);

CREATE PUBLICATION coaching_outbox FOR TABLE outbox_event;

DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_roles WHERE rolname = 'debezium') THEN
        GRANT SELECT ON outbox_event TO debezium;
    END IF;
END
$$;
