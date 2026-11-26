package io.github.caidue.deuce.lab.application.live;

import java.time.Instant;

/**
 * One message of the lab's live stream to the UI: a saga step arrived, a run changed, a fault started or ended, or the
 * gateway answered a booking attempt (rush hour, ADR 0014). At most one of {@code step}, {@code run}, {@code fault}
 * and {@code gate} is set, as named by {@code type}.
 */
public record LiveEvent(String type, StepUpdate step, RunUpdate run, FaultUpdate fault, GateUpdate gate, Instant at) {

    public static LiveEvent step(StepUpdate step, Instant at) {
        return new LiveEvent("step", step, null, null, null, at);
    }

    public static LiveEvent run(RunUpdate run, Instant at) {
        return new LiveEvent("run", null, run, null, null, at);
    }

    public static LiveEvent fault(FaultUpdate fault, Instant at) {
        return new LiveEvent("fault", null, null, fault, null, at);
    }

    public static LiveEvent gate(GateUpdate gate, Instant at) {
        return new LiveEvent("gate", null, null, null, gate, at);
    }

    public static LiveEvent heartbeat(Instant at) {
        return new LiveEvent("heartbeat", null, null, null, null, at);
    }
}
