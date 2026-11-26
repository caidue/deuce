package io.github.caidue.deuce.lab.domain;

import java.util.Objects;

/**
 * What a scenario breaks. On a network link between services: LATENCY adds {@code millis} in each direction for the
 * whole run; CUT refuses connections for {@code millis}, then the link is restored. RAIN (ADR 0013) rains on the
 * outdoor courts for {@code millis} of club time around the booked slot, after the booking was confirmed.
 *
 * @param link the Toxiproxy proxy name, e.g. orchestrator-to-payment, or {@link #OUTDOOR_COURTS} for rain
 */
public record Fault(Kind kind, String link, int millis) {

    public static final String ORCHESTRATOR_TO_PAYMENT = "orchestrator-to-payment";
    public static final String OUTDOOR_COURTS = "outdoor-courts";

    public enum Kind {
        LATENCY,
        CUT,
        RAIN,
        /** The payment provider cannot reach the payee {@code link} (e.g. coach:mila) for {@code millis} (ADR 0019). */
        UNREACHABLE
    }

    public Fault {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(link, "link");
        if (millis <= 0) {
            throw new IllegalArgumentException("millis must be positive");
        }
    }

    /** Whether Toxiproxy sets it; rain is set through weather-service, an unreachable payee at payment-service. */
    public boolean onTheNetwork() {
        return kind == Kind.LATENCY || kind == Kind.CUT;
    }
}
