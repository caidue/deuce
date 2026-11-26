-- The entry lists a tournament run showed (ADR 0017, ADR 0020), in order, so the run can be replayed like a saga.
CREATE TABLE run_board (
    seq          bigserial    PRIMARY KEY,
    run_id       uuid         NOT NULL REFERENCES lab_run (id),
    recorded_at  timestamptz  NOT NULL,
    board        jsonb        NOT NULL
);

CREATE INDEX run_board_by_run ON run_board (run_id, seq);
