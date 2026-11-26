package io.github.caidue.deuce.lab.domain;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * What a lab run sets up: the players' memberships, the payment provider's faults, and a network fault or rain. Most
 * scenarios play a doubles booking; LESSON_* play a coach lesson (ADR 0018), TOURNAMENT_ENTRIES a tournament's entry
 * list (ADR 0017, ADR 0019).
 */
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
            List.of("MEMBER", "MEMBER", "MEMBER", "MEMBER"), Optional.empty(), 0, Optional.empty()),
    LESSON_COACH_UNREACHABLE(Kind.LESSON, "A lesson with Mila (ADR 0018). The bank cannot reach the coach until 6 s after "
            + "the lesson is booked: the lesson stays booked, the club is paid at once, the coach as soon as the bank gets through",
            List.of("MEMBER"), Optional.empty(), Optional.of(new Fault(Fault.Kind.UNREACHABLE, Lesson.COACH_PAYEE, 6000))),
    LESSON_DECLINED(Kind.LESSON, "A lesson with Mila, but the player's card is declined. The court was already confirmed, "
            + "so it is given back; nobody was paid, so nothing needs a refund",
            List.of("MEMBER"), Optional.of(0), Optional.empty()),
    LESSON_CANCELLED(Kind.LESSON, "A settled lesson with Mila is cancelled in time (ADR 0021). The player is refunded at "
            + "once; the bank cannot reach the coach for 6 s, so the coach gives the payout back later, never not",
            List.of("MEMBER"), Optional.empty(), Optional.of(new Fault(Fault.Kind.UNREACHABLE, Lesson.COACH_PAYEE, 6000))),
    LESSON_CANCELLED_LATE(Kind.LESSON, "A lesson with Mila a few hours from now is cancelled late (ADR 0022). The club keeps "
            + "its court fee, the player gets the rest back, and only the coach gives the payout back",
            List.of("MEMBER"), Optional.empty(), Optional.empty()),
    TOURNAMENT_ENTRIES(Kind.TOURNAMENT, "Entries open for a club cup with a draw of eight (ADR 0017): sixteen members enter "
            + "at once. The eight best ratings get in, whatever order they arrive in; then the top seed withdraws and the "
            + "first on the waitlist moves up",
            Collections.nCopies(16, "MEMBER"), Optional.empty(), Optional.empty());

    /** What a run plays: a doubles booking with the chosen saga variant, a lesson, or a tournament's entries. */
    public enum Kind {
        DOUBLES,
        LESSON,
        TOURNAMENT
    }

    /** Lesson runs book this coach; the payout to them is the one LESSON_COACH_UNREACHABLE holds up. */
    public static final class Lesson {
        public static final String COACH = "mila";
        public static final String COACH_PAYEE = "coach:" + COACH;

        private Lesson() {}
    }

    private final Kind kind;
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
        this(Kind.DOUBLES, description, memberships, declinedPlayer, providerDelayMillis, fault);
    }

    Scenario(Kind kind, String description, List<String> memberships, Optional<Integer> declinedPlayer,
             Optional<Fault> fault) {
        this(kind, description, memberships, declinedPlayer, 0, fault);
    }

    Scenario(Kind kind, String description, List<String> memberships, Optional<Integer> declinedPlayer,
             int providerDelayMillis, Optional<Fault> fault) {
        this.kind = kind;
        this.description = description;
        this.memberships = memberships;
        this.declinedPlayer = declinedPlayer;
        this.providerDelayMillis = providerDelayMillis;
        this.fault = fault;
    }

    public Kind kind() {
        return kind;
    }

    /**
     * The saga type a run of this scenario has: lessons and tournaments are not played with a doubles variant, so their
     * runs are named {@code lesson} and {@code tournament}; empty for doubles, where the run picks the variant.
     */
    public Optional<String> fixedSagaType() {
        return switch (kind) {
            case DOUBLES -> Optional.empty();
            case LESSON -> Optional.of("lesson");
            case TOURNAMENT -> Optional.of("tournament");
        };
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
    /** LESSON_CANCELLED(_LATE): the lesson is booked, settled, then cancelled; a fault hits the cancellation. */
    public boolean cancelsTheLesson() {
        return this == LESSON_CANCELLED || this == LESSON_CANCELLED_LATE;
    }

    /** LESSON_CANCELLED_LATE books a lesson within the next 24 hours, so its cancellation costs the court fee. */
    public boolean booksSoon() {
        return this == LESSON_CANCELLED_LATE;
    }

    public int rushGroups() {
        return this == RUSH_HOUR ? 12 : 0;
    }
}
