-- A reservation counts against the quota only until its slot ends: a played booking frees the quota.
-- Rows from before this migration come from local test runs and have no slot end; they stop counting.
ALTER TABLE quota_reservation ADD COLUMN slot_ends_at timestamptz;
UPDATE quota_reservation SET slot_ends_at = created_at;
ALTER TABLE quota_reservation ALTER COLUMN slot_ends_at SET NOT NULL;
