package io.github.caidue.deuce.orchestrator.application.command.port;

import io.github.caidue.deuce.orchestrator.application.saga.Hold;
import io.github.caidue.deuce.orchestrator.application.saga.SagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.StepResult;
import java.util.UUID;

/** booking-service as a saga participant (contracts/openapi/booking-service.yaml). */
public interface BookingParticipant {

    Hold hold(SagaRequest request, String sagaType);

    StepResult confirm(UUID bookingId);

    void fail(UUID bookingId, String reason);
}
