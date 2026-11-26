package io.github.caidue.deuce.lab.domain;

import java.util.List;
import java.util.Optional;

/** What a lab run sets up before it books: the players' memberships and the payment provider's faults. */
public enum Scenario {

    EVERYONE_PAYS("Four members book and every payment goes through",
            List.of("MEMBER", "MEMBER", "MEMBER", "MEMBER"), Optional.empty(), 0),
    PAYMENT_DECLINED("The third player's payment is declined, so the others are refunded",
            List.of("MEMBER", "MEMBER", "MEMBER", "MEMBER"), Optional.of(2), 0),
    NO_MEMBERSHIP("The fourth player has no membership, so nobody is charged",
            List.of("MEMBER", "MEMBER", "MEMBER", "NONE"), Optional.empty(), 0),
    SLOW_PAYMENT("Every payment takes 1.5 s; the booking still succeeds, just slower",
            List.of("MEMBER", "MEMBER", "MEMBER", "MEMBER"), Optional.empty(), 1500);

    private final String description;
    private final List<String> memberships;
    private final Optional<Integer> declinedPlayer;
    private final int providerDelayMillis;

    Scenario(String description, List<String> memberships, Optional<Integer> declinedPlayer, int providerDelayMillis) {
        this.description = description;
        this.memberships = memberships;
        this.declinedPlayer = declinedPlayer;
        this.providerDelayMillis = providerDelayMillis;
    }

    public String description() {
        return description;
    }

    /** The memberships of the four players, in booking order. */
    public List<String> memberships() {
        return memberships;
    }

    /** The players whose payments the provider declines. */
    public List<String> declined(List<String> playerIds) {
        return declinedPlayer.map(index -> List.of(playerIds.get(index))).orElse(List.of());
    }

    public int providerDelayMillis() {
        return providerDelayMillis;
    }
}
