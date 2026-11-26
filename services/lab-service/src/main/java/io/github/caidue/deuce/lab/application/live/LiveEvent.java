package io.github.caidue.deuce.lab.application.live;

import java.time.Instant;

/**
 * One message of the lab's live stream to the UI: a saga step arrived, a run changed, or a network fault started or
 * ended. At most one of {@code step}, {@code run} and {@code fault} is set, as named by {@code type}.
 */
public record LiveEvent(String type, StepUpdate step, RunUpdate run, FaultUpdate fault, Instant at) {

    public static LiveEvent step(StepUpdate step, Instant at) {
        return new LiveEvent("step", step, null, null, at);
    }

    public static LiveEvent run(RunUpdate run, Instant at) {
        return new LiveEvent("run", null, run, null, at);
    }

    public static LiveEvent fault(FaultUpdate fault, Instant at) {
        return new LiveEvent("fault", null, null, fault, at);
    }

    public static LiveEvent heartbeat(Instant at) {
        return new LiveEvent("heartbeat", null, null, null, at);
    }
}
