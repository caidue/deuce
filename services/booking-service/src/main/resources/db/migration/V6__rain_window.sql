-- Rain booking-service has heard of (RainStarted, ADR 0013): no outdoor court can be held inside a window.
CREATE TABLE rain_window (
    starts_at  timestamptz  NOT NULL,
    ends_at    timestamptz  NOT NULL,
    CHECK (ends_at > starts_at)
);

CREATE INDEX rain_window_by_time ON rain_window (starts_at, ends_at);
