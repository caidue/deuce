package io.github.caidue.deuce.tournament.domain;

/** A business answer, not a failure: the entry or withdrawal is not possible. */
public final class EntryRefused extends RuntimeException {

    public enum Reason {
        TOURNAMENT_NOT_FOUND,
        PLAYER_NOT_FOUND,
        NOT_A_MEMBER,
        ENTRIES_CLOSED,
        ALREADY_ENTERED,
        NOT_ENTERED,
        TOURNAMENT_STARTED
    }

    private final Reason reason;

    public EntryRefused(Reason reason, String detail) {
        super(detail);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
