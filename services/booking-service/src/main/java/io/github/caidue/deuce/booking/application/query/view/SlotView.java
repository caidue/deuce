package io.github.caidue.deuce.booking.application.query.view;

import java.time.Instant;

public record SlotView(Instant startsAt, Instant endsAt, Status status) {

    public enum Status {
        FREE,
        HELD,
        BOOKED
    }
}
