package io.github.caidue.deuce.lab.application.query.view;

import java.time.Instant;
import java.util.List;

/** One entry list of a tournament run, as the live stream showed it (ADR 0019, ADR 0020); for replays. */
public record BoardView(String name, int drawSize, List<Place> draw, List<Place> waitlist, String playerId, String change,
                        Instant at) {

    public record Place(String playerId, int rating) {}
}
