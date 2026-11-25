package io.github.caidue.deuce.orchestrator.application.saga;

/** A participant's business answer. Technical failures are exceptions and are retried, these are not. */
public record StepResult(boolean succeeded, String reason) {

    public static StepResult ok() {
        return new StepResult(true, null);
    }

    public static StepResult rejected(String reason) {
        return new StepResult(false, reason);
    }
}
