package io.github.caidue.deuce.coaching.application.saga;

/** A business answer of a step: done, or no with a reason. Technical failures are exceptions, and Temporal retries. */
public record StepResult(boolean succeeded, String reason) {

    public static StepResult ok() {
        return new StepResult(true, null);
    }

    public static StepResult no(String reason) {
        return new StepResult(false, reason);
    }
}
