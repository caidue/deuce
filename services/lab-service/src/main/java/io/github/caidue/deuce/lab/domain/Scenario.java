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
            List.of("MEMBER", "MEMBER", "MEMBER", "MEMBER"), Optional.empty(), 1500),
    MUDDY_ROAD("The road from the orchestrator to the bank adds 400 ms each way; choreography does not use it",
            List.of("MEMBER", "MEMBER", "MEMBER", "MEMBER"), Optional.empty(), 0,
            Optional.of(new NetworkFault(NetworkFault.Kind.LATENCY, NetworkFault.ORCHESTRATOR_TO_PAYMENT, 400))),
    BANK_UNREACHABLE("The orchestrator cannot reach the bank for 4 s; Temporal retries the charge until it can",
            List.of("MEMBER", "MEMBER", "MEMBER", "MEMBER"), Optional.empty(), 0,
            Optional.of(new NetworkFault(NetworkFault.Kind.CUT, NetworkFault.ORCHESTRATOR_TO_PAYMENT, 4000)));

    private final String description;
    private final List<String> memberships;
    private final Optional<Integer> declinedPlayer;
    private final int providerDelayMillis;
    private final Optional<NetworkFault> networkFault;

    Scenario(String description, List<String> memberships, Optional<Integer> declinedPlayer, int providerDelayMillis) {
        this(description, memberships, declinedPlayer, providerDelayMillis, Optional.empty());
    }

    Scenario(String description, List<String> memberships, Optional<Integer> declinedPlayer, int providerDelayMillis,
             Optional<NetworkFault> networkFault) {
        this.description = description;
        this.memberships = memberships;
        this.declinedPlayer = declinedPlayer;
        this.providerDelayMillis = providerDelayMillis;
        this.networkFault = networkFault;
    }

    /** A fault on a network link between services, set before the booking (Toxiproxy). */
    public Optional<NetworkFault> networkFault() {
        return networkFault;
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
