package io.github.caidue.deuce.orchestrator.adapter.out.temporal;

import io.github.caidue.deuce.orchestrator.application.command.port.SagaRunner;
import io.github.caidue.deuce.orchestrator.application.saga.SagaOutcome;
import io.github.caidue.deuce.orchestrator.application.saga.SagaRequest;
import io.temporal.api.enums.v1.WorkflowIdConflictPolicy;
import io.temporal.api.enums.v1.WorkflowIdReusePolicy;
import io.temporal.client.WorkflowExecutionAlreadyStarted;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowOptions;
import io.temporal.client.WorkflowStub;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Starts the EpicSaga workflow by name (no dependency on the workflow class); the workflow id is the saga type and
 * the booking id.
 * A repeated request joins the running saga, or gets the result of the finished one; a booking never runs twice.
 */
@ApplicationScoped
class TemporalSagaRunner implements SagaRunner {

    static final String EPIC_SAGA = "EpicSaga";

    private final WorkflowClient client;
    private final String taskQueue;
    private final Duration wait;

    TemporalSagaRunner(WorkflowClient client,
                       @ConfigProperty(name = "quarkus.temporal.worker.task-queue") String taskQueue,
                       @ConfigProperty(name = "deuce.orchestrator.epic-wait") Duration wait) {
        this.client = client;
        this.taskQueue = taskQueue;
        this.wait = wait;
    }

    @Override
    public Optional<SagaOutcome> run(SagaRequest request) {
        WorkflowStub saga = startOrFind(request);
        try {
            return Optional.of(saga.getResult(wait.toMillis(), TimeUnit.MILLISECONDS, SagaOutcome.class));
        } catch (TimeoutException e) {
            return Optional.empty();
        }
    }

    @Override
    public void start(SagaRequest request) {
        startOrFind(request);
    }

    private WorkflowStub startOrFind(SagaRequest request) {
        String workflowId = request.sagaType() + "-" + request.bookingId();
        WorkflowStub saga = client.newUntypedWorkflowStub(EPIC_SAGA, WorkflowOptions.newBuilder()
                .setTaskQueue(taskQueue)
                .setWorkflowId(workflowId)
                .setWorkflowIdConflictPolicy(WorkflowIdConflictPolicy.WORKFLOW_ID_CONFLICT_POLICY_USE_EXISTING)
                .setWorkflowIdReusePolicy(WorkflowIdReusePolicy.WORKFLOW_ID_REUSE_POLICY_REJECT_DUPLICATE)
                .build());
        try {
            saga.start(request);
            return saga;
        } catch (WorkflowExecutionAlreadyStarted finishedBefore) {
            return client.newUntypedWorkflowStub(workflowId, Optional.empty(), Optional.of(EPIC_SAGA));
        }
    }
}
