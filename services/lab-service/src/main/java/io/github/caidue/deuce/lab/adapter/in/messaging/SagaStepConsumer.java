package io.github.caidue.deuce.lab.adapter.in.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lab.adapter.in.messaging.contract.SagaStepV1;
import io.github.caidue.deuce.lab.application.command.RecordSagaStepCommand;
import io.github.caidue.deuce.lab.application.command.RecordSagaStepUseCase;
import io.github.caidue.deuce.lab.domain.SagaStep;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.jboss.logging.Logger;

/** Collects the saga steps every participant reports (ADR 0011). Duplicates are dropped by step id. */
@ApplicationScoped
class SagaStepConsumer {

    private static final Logger LOG = Logger.getLogger(SagaStepConsumer.class);

    private final RecordSagaStepUseCase recordStep;
    private final ObjectMapper json;

    SagaStepConsumer(RecordSagaStepUseCase recordStep, ObjectMapper json) {
        this.recordStep = recordStep;
        this.json = json;
    }

    @Incoming("saga-steps")
    public void on(String value) {
        SagaStepV1 step;
        try {
            step = json.readValue(value, SagaStepV1.class);
        } catch (JsonProcessingException e) {
            LOG.warnf("Skipping a saga step that does not match the contract: %s", e.getOriginalMessage());
            return;   // telemetry: a bad record must not stop the stream
        }
        recordStep.handle(new RecordSagaStepCommand(new SagaStep(step.getStepId(), step.getSagaId(),
                step.getSagaType(), step.getService(), step.getStep().value(), step.getCompensation(),
                step.getOutcome() == SagaStepV1.Outcome.REJECTED, step.getReason(), step.getPlayerId(),
                step.getAmountCents(), step.getOccurredAt())));
    }
}
