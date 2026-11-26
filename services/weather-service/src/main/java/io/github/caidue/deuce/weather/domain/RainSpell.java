package io.github.caidue.deuce.weather.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** A period of rain over the club: outdoor courts cannot be played from startsAt until endsAt. */
public record RainSpell(UUID id, Instant startsAt, Instant endsAt) {

    public RainSpell {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(startsAt, "startsAt");
        Objects.requireNonNull(endsAt, "endsAt");
        if (!endsAt.isAfter(startsAt)) {
            throw new IllegalArgumentException("Rain must end after it starts");
        }
    }

    /** Rain that was just forecast or observed, and the event that announces it. */
    public static Forecast forecast(UUID id, Instant startsAt, Instant endsAt, Instant now) {
        RainSpell spell = new RainSpell(id, startsAt, endsAt);
        return new Forecast(spell, new RainStarted(id, startsAt, endsAt, now));
    }

    public record Forecast(RainSpell spell, RainStarted event) {}

    public record RainStarted(UUID rainId, Instant startsAt, Instant endsAt, Instant occurredAt) {}
}
