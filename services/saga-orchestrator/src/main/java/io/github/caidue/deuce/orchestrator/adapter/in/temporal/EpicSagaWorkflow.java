package io.github.caidue.deuce.orchestrator.adapter.in.temporal;

import io.github.caidue.deuce.orchestrator.application.saga.SagaOutcome;
import io.github.caidue.deuce.orchestrator.application.saga.SagaRequest;
import io.temporal.workflow.WorkflowInterface;
import io.temporal.workflow.WorkflowMethod;

@WorkflowInterface
public interface EpicSagaWorkflow {

    /** Workflow type name; TemporalSagaRunner starts it by this name. */
    String TYPE = "EpicSaga";

    @WorkflowMethod(name = TYPE)
    SagaOutcome run(SagaRequest request);
}
