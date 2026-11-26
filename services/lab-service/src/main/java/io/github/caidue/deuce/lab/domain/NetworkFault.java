package io.github.caidue.deuce.lab.domain;

import java.util.Objects;

/**
 * A fault on one network link between services. LATENCY adds {@code millis} in each direction for the whole run;
 * CUT refuses connections for {@code millis}, then the link is restored.
 *
 * @param link the Toxiproxy proxy name, e.g. orchestrator-to-payment
 */
public record NetworkFault(Kind kind, String link, int millis) {

    public static final String ORCHESTRATOR_TO_PAYMENT = "orchestrator-to-payment";

    public enum Kind {
        LATENCY,
        CUT
    }

    public NetworkFault {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(link, "link");
        if (millis <= 0) {
            throw new IllegalArgumentException("millis must be positive");
        }
    }
}
