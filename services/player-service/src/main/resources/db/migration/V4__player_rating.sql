-- Playing strength (ADR 0017): tournaments rank their entries by it. Higher is stronger.
ALTER TABLE player ADD COLUMN rating integer NOT NULL DEFAULT 1000 CHECK (rating BETWEEN 0 AND 3000);
