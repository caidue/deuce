package io.github.caidue.deuce.tournament.application.query.view;

/**
 * Where a player stands: {@code IN_DRAW} at rank {@code position}, {@code WAITLISTED} at place {@code position},
 * or {@code WITHDRAWN} (no position).
 */
public record EntryView(String playerId, int rating, String status, Integer position) {

    /** The entry at {@code rank} (1 = best) of a list whose first {@code drawSize} are in the draw. */
    public static EntryView ranked(String playerId, int rating, int rank, int drawSize) {
        return rank <= drawSize
                ? new EntryView(playerId, rating, "IN_DRAW", rank)
                : new EntryView(playerId, rating, "WAITLISTED", rank - drawSize);
    }

    public static EntryView withdrawn(String playerId, int rating) {
        return new EntryView(playerId, rating, "WITHDRAWN", null);
    }
}
