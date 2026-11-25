package io.github.caidue.deuce.booking.domain;

import java.util.Objects;

public record CourtId(String value) {

    public CourtId {
        Objects.requireNonNull(value, "court id");
        if (value.isBlank()) {
            throw new IllegalArgumentException("court id must not be blank");
        }
    }
}
