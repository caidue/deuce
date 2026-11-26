-- Lab runs (ADR 0011): a scenario played through one saga variant, with its measured result.
CREATE TABLE lab_run (
    id                uuid          PRIMARY KEY,
    scenario          varchar(32)   NOT NULL,
    saga_type         varchar(32)   NOT NULL,
    status            varchar(16)   NOT NULL CHECK (status IN ('QUEUED', 'RUNNING', 'FINISHED', 'ABORTED')),
    requested_at      timestamptz   NOT NULL,
    booking_id        uuid,
    started_at        timestamptz,
    outcome           varchar(16),
    failure_reason    varchar(64),
    invariants        text          NOT NULL DEFAULT '[]',   -- JSON array of {name, holds, detail}
    latency_ms        bigint,
    inconsistency_ms  bigint,
    settled_ms        bigint,
    steps             integer,
    compensations     integer,
    services          integer,
    error             varchar(1000),
    finished_at       timestamptz
);

CREATE INDEX lab_run_queued ON lab_run (requested_at) WHERE status = 'QUEUED';
CREATE INDEX lab_run_latest ON lab_run (requested_at DESC);

-- Saga steps reported by the participants (lab.saga-steps), of every saga, not only the lab's runs.
CREATE TABLE saga_step (
    step_id       uuid          PRIMARY KEY,
    saga_id       uuid          NOT NULL,
    saga_type     varchar(32),
    service       varchar(64)   NOT NULL,
    step          varchar(32)   NOT NULL,
    compensation  boolean       NOT NULL,
    rejected      boolean       NOT NULL,
    reason        varchar(64),
    player_id     varchar(255),
    amount_cents  bigint,
    occurred_at   timestamptz   NOT NULL,
    received_at   timestamptz   NOT NULL DEFAULT now()
);

CREATE INDEX saga_step_by_saga ON saga_step (saga_id, occurred_at);
