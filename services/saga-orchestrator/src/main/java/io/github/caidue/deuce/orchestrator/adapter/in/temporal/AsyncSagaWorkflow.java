package io.github.caidue.deuce.orchestrator.adapter.in.temporal;

import io.github.caidue.deuce.orchestrator.application.saga.AsyncSagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.SagaOutcome;
import io.temporal.workflow.SignalMethod;
import io.temporal.workflow.WorkflowInterface;
import io.temporal.workflow.WorkflowMethod;

@WorkflowInterface
public interface AsyncSagaWorkflow {

    /** Workflow type name; TemporalSagaRunner starts it by this name. */
    String TYPE = "AsyncSaga";

    /** Signal name; TemporalSagaSignals sends participants' answers by this name. */
    String REPLY = "reply";

    @WorkflowMethod(name = TYPE)
    SagaOutcome run(AsyncSagaRequest request);

    @SignalMethod(name = REPLY)
    void reply(String type, String reason);
}
