package io.github.caidue.deuce.orchestrator.application.saga;

/** A participant's answer: the event type it published (e.g. QuotaRejected) and, for refusals, why. */
public record Reply(String type, String reason) {

    public boolean is(String expected) {
        return type.equals(expected);
    }
}
