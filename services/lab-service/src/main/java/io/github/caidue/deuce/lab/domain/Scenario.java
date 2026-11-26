package io.github.caidue.deuce.lab.domain;

import java.util.List;
import java.util.Optional;

/** What a lab run sets up: the players' memberships, the payment provider's faults, and a network fault or rain. */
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
            Optional.of(new Fault(Fault.Kind.LATENCY, Fault.ORCHESTRATOR_TO_PAYMENT, 400))),
    BANK_UNREACHABLE("The orchestrator cannot reach the bank for 4 s; Temporal retries the charge until it can",
            List.of("MEMBER", "MEMBER", "MEMBER", "MEMBER"), Optional.empty(), 0,
            Optional.of(new Fault(Fault.Kind.CUT, Fault.ORCHESTRATOR_TO_PAYMENT, 4000))),
    RAIN("After the booking is confirmed it rains on the outdoor courts. A booking made just before on another court "
            + "gets the indoor court; this one waits, is cancelled, and every player is refunded",
            List.of("MEMBER", "MEMBER", "MEMBER", "MEMBER"), Optional.empty(), 0,
            Optional.of(new Fault(Fault.Kind.RAIN, Fault.OUTDOOR_COURTS, 60 * 60 * 1000))),
    RUSH_HOUR("Sunday 10:00: twelve groups want the four courts at once, through the gateway. Each court goes to one "
            + "group; the others find it taken, and those who keep trying are turned back at the gate",
            List.of("MEMBER", "MEMBER", "MEMBER", "MEMBER"), Optional.empty(), 0, Optional.empty());

    private final String description;
    private final List<String> memberships;
    private final Optional<Integer> declinedPlayer;
    private final int providerDelayMillis;
    private final Optional<Fault> fault;

    Scenario(String description, List<String> memberships, Optional<Integer> declinedPlayer, int providerDelayMillis) {
        this(description, memberships, declinedPlayer, providerDelayMillis, Optional.empty());
    }

    Scenario(String description, List<String> memberships, Optional<Integer> declinedPlayer, int providerDelayMillis,
             Optional<Fault> fault) {
        this.description = description;
        this.memberships = memberships;
        this.declinedPlayer = declinedPlayer;
        this.providerDelayMillis = providerDelayMillis;
        this.fault = fault;
    }

    /** A fault on a network link between services, set before the booking (Toxiproxy), or rain after it. */
    public Optional<Fault> fault() {
        return fault;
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

    public boolean rains() {
        return fault.filter(f -> f.kind() == Fault.Kind.RAIN).isPresent();
    }

    /** How many groups rush the club at once (ADR 0014); 0 for a scenario with one booking. */
    public int rushGroups() {
        return this == RUSH_HOUR ? 12 : 0;
    }
}
