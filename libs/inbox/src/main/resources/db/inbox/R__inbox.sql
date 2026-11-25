-- Table of libs/inbox (ADR 0008). A service adds classpath:db/inbox to quarkus.flyway.locations.
-- Repeatable and idempotent, so a new library version can add to it without clashing with service migrations.
CREATE TABLE IF NOT EXISTS processed_message (
    consumer     varchar(255) NOT NULL,
    message_id   varchar(255) NOT NULL,
    processed_at timestamptz  NOT NULL DEFAULT now(),
    PRIMARY KEY (consumer, message_id)
);
