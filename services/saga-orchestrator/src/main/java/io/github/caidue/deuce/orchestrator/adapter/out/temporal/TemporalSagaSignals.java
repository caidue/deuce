package io.github.caidue.deuce.orchestrator.adapter.out.temporal;

import io.github.caidue.deuce.orchestrator.application.command.port.SagaSignals;
import io.github.caidue.deuce.orchestrator.application.saga.Reply;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowNotFoundException;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.UUID;
import org.jboss.logging.Logger;

/** Signals the running async saga ("reply"), found by its workflow id. A finished or unknown saga is skipped. */
@ApplicationScoped
class TemporalSagaSignals implements SagaSignals {

    private static final Logger LOG = Logger.getLogger(TemporalSagaSignals.class);

    private final WorkflowClient client;

    TemporalSagaSignals(WorkflowClient client) {
        this.client = client;
    }

    @Override
    public void reply(String sagaType, UUID bookingId, Reply reply) {
        try {
            client.newUntypedWorkflowStub(sagaType + "-" + bookingId).signal("reply", reply.type(), reply.reason());
        } catch (WorkflowNotFoundException e) {
            LOG.debugf("No running saga %s-%s for %s", sagaType, bookingId, reply.type());
        }
    }
}
