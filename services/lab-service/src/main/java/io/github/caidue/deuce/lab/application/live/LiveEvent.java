package io.github.caidue.deuce.lab.application.live;

import java.time.Instant;

/**
 * One message of the lab's live stream to the UI: a saga step arrived, or a run changed. Exactly one of
 * {@code step} and {@code run} is set, as named by {@code type}.
 */
public record LiveEvent(String type, StepUpdate step, RunUpdate run, Instant at) {

    public static LiveEvent step(StepUpdate step, Instant at) {
        return new LiveEvent("step", step, null, at);
    }

    public static LiveEvent run(RunUpdate run, Instant at) {
        return new LiveEvent("run", null, run, at);
    }
}
