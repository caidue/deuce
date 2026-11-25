-- Our ledger: one row per charge attempt, unique per idempotency key.
CREATE TABLE charge (
    id                 uuid         PRIMARY KEY,
    booking_id         uuid         NOT NULL,
    player_id          varchar(255) NOT NULL,
    amount_cents       bigint       NOT NULL CHECK (amount_cents > 0),
    idempotency_key    varchar(255) NOT NULL UNIQUE,
    provider_reference varchar(64),
    status             varchar(16)  NOT NULL CHECK (status IN ('CAPTURED', 'DECLINED', 'REFUNDED')),
    created_at         timestamptz  NOT NULL DEFAULT now()
);

CREATE INDEX charge_by_booking ON charge (booking_id);

-- Anthology saga: what payment-service knows about a booking it has to charge.
CREATE TABLE payment_intent (
    booking_id     uuid        PRIMARY KEY,
    saga_type      varchar(32),
    quota_reserved boolean     NOT NULL,
    status         varchar(16) NOT NULL CHECK (status IN ('OPEN', 'COMPLETED', 'FAILED', 'CANCELLED'))
);

CREATE TABLE payment_intent_share (
    booking_id   uuid         NOT NULL REFERENCES payment_intent (booking_id),
    position     integer      NOT NULL,
    player_id    varchar(255) NOT NULL,
    amount_cents bigint       NOT NULL,
    PRIMARY KEY (booking_id, position)
);

-- The simulated payment provider's own ledger, written in separate transactions like an external system.
CREATE TABLE psp_transaction (
    reference       uuid         PRIMARY KEY,
    idempotency_key varchar(255) NOT NULL UNIQUE,
    player_id       varchar(255) NOT NULL,
    amount_cents    bigint       NOT NULL,
    status          varchar(16)  NOT NULL CHECK (status IN ('CAPTURED', 'DECLINED', 'REFUNDED')),
    created_at      timestamptz  NOT NULL
);

-- Transactional outbox (ADR 0009), relayed to payment.events.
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

CREATE PUBLICATION payment_outbox FOR TABLE outbox_event;

DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_roles WHERE rolname = 'debezium') THEN
        GRANT SELECT ON outbox_event TO debezium;
    END IF;
END
$$;
