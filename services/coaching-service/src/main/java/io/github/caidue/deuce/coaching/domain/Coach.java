package io.github.caidue.deuce.coaching.domain;

import java.util.Objects;

/** A coach and the price of one hour: the club keeps the court fee, the coach gets the rest. */
public record Coach(String id, String name, long lessonPriceCents, long courtFeeCents) {

    public Coach {
        Objects.requireNonNull(id, "id");
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("a coach needs a name");
        }
        if (courtFeeCents <= 0 || lessonPriceCents <= courtFeeCents) {
            throw new IllegalArgumentException("the court fee is positive and less than the lesson price");
        }
    }
}
