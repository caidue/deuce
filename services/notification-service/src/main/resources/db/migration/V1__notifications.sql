CREATE TABLE notification (
    id         uuid         PRIMARY KEY,
    player_id  varchar(255) NOT NULL,
    booking_id uuid         NOT NULL,
    kind       varchar(32)  NOT NULL,
    text       varchar(1000) NOT NULL,
    created_at timestamptz  NOT NULL
);

CREATE INDEX notification_player ON notification (player_id, created_at DESC);
