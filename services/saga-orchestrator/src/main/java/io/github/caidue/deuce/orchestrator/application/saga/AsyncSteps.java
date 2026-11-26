package io.github.caidue.deuce.orchestrator.application.saga;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;

/**
 * What the async orchestrated sagas need from their runtime: send a command, and wait for one of the participants'
 * answers. In Temporal, sending is an activity and answers arrive as signals.
 */
public interface AsyncSteps {

    /** Sends the command; {@code reason} explains a compensation (FAIL_BOOKING, REFUND_BOOKING). */
    void send(ParticipantCommand command, String reason);

    /** Waits for an answer of one of the types; empty when the timeout passed first. */
    Optional<Reply> await(Set<String> types, Duration timeout);
}
