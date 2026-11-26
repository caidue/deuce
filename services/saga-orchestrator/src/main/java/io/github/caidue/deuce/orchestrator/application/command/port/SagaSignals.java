package io.github.caidue.deuce.orchestrator.application.command.port;

import io.github.caidue.deuce.orchestrator.application.saga.Reply;
import java.util.UUID;

/** Delivers a participant's answer to the running saga it belongs to. Unknown or finished sagas ignore it. */
public interface SagaSignals {

    void reply(String sagaType, UUID bookingId, Reply reply);
}
