package io.github.caidue.deuce.player.domain;

public record QuotaRejection(String playerId, Reason reason) {

    public enum Reason {
        UNKNOWN_PLAYER,
        NO_MEMBERSHIP,
        QUOTA_EXCEEDED
    }
}
