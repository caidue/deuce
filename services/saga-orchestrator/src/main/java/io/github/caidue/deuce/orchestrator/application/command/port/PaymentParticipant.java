package io.github.caidue.deuce.orchestrator.application.command.port;

import io.github.caidue.deuce.orchestrator.application.saga.ShareDue;
import io.github.caidue.deuce.orchestrator.application.saga.StepResult;
import java.util.UUID;

/** payment-service as a saga participant (contracts/openapi/payment-service.yaml). */
public interface PaymentParticipant {

    StepResult charge(UUID bookingId, ShareDue share, String idempotencyKey);

    void refundAll(UUID bookingId);
}
