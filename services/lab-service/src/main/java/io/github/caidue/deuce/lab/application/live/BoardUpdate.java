package io.github.caidue.deuce.lab.application.live;

import java.util.List;

/**
 * A tournament's entry list after one change (ADR 0017, ADR 0019): draw and waitlist best first, and what just
 * happened: {@code playerId} {@code change} (IN_DRAW, WAITLISTED or WITHDRAWN).
 */
public record BoardUpdate(String name, int drawSize, List<Place> draw, List<Place> waitlist, String playerId,
                          String change) {

    public record Place(String playerId, int rating) {}
}
