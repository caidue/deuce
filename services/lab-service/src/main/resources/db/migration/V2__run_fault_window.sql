-- When a run's network fault was active (ADR 0011), so a replay can show it next to the steps.
ALTER TABLE lab_run
    ADD COLUMN fault_kind        varchar(16),
    ADD COLUMN fault_link        varchar(64),
    ADD COLUMN fault_millis      integer,
    ADD COLUMN fault_started_at  timestamptz,
    ADD COLUMN fault_ended_at    timestamptz;
