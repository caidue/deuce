package io.github.caidue.deuce.tournament.domain;

import java.util.Objects;
import java.util.OptionalInt;

/** A player whose status changed, published as TournamentEntryChanged. Places that only shift on the waitlist are not changes. */
public record EntryChange(String playerId, EntryStatus status, OptionalInt position, Reason reason) {

    public enum Reason {
        /** The player's own entry. */
        ENTERED,
        /** A stronger entrant took the player's place in the draw. */
        MOVED_TO_WAITLIST,
        /** A withdrawal opened a place in the draw. */
        MOVED_INTO_DRAW,
        /** The player's own withdrawal. */
        WITHDRAWN
    }

    public EntryChange {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(reason, "reason");
    }

    static EntryChange of(String playerId, Standing standing, Reason reason) {
        return new EntryChange(playerId, standing.status(), OptionalInt.of(standing.position()), reason);
    }
}
