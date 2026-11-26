package io.github.caidue.deuce.orchestrator.adapter.out.temporal;

import io.github.caidue.deuce.orchestrator.application.command.port.SagaRunner;
import io.github.caidue.deuce.orchestrator.application.saga.AsyncSagaRequest;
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
import java.util.UUID;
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
    static final String ASYNC_SAGA = "AsyncSaga";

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
        return awaitResult(startOrFind(EPIC_SAGA, request.sagaType(), request.bookingId(), request));
    }

    @Override
    public void start(SagaRequest request) {
        startOrFind(EPIC_SAGA, request.sagaType(), request.bookingId(), request);
    }

    @Override
    public Optional<SagaOutcome> runAsync(AsyncSagaRequest request) {
        return awaitResult(startOrFind(ASYNC_SAGA, request.sagaType(), request.bookingId(), request));
    }

    @Override
    public void startAsync(AsyncSagaRequest request) {
        startOrFind(ASYNC_SAGA, request.sagaType(), request.bookingId(), request);
    }

    private Optional<SagaOutcome> awaitResult(WorkflowStub saga) {
        try {
            return Optional.of(saga.getResult(wait.toMillis(), TimeUnit.MILLISECONDS, SagaOutcome.class));
        } catch (TimeoutException e) {
            return Optional.empty();
        }
    }

    private WorkflowStub startOrFind(String workflowType, String sagaType, UUID bookingId, Object request) {
        String workflowId = sagaType + "-" + bookingId;
        WorkflowStub saga = client.newUntypedWorkflowStub(workflowType, WorkflowOptions.newBuilder()
                .setTaskQueue(taskQueue)
                .setWorkflowId(workflowId)
                .setWorkflowIdConflictPolicy(WorkflowIdConflictPolicy.WORKFLOW_ID_CONFLICT_POLICY_USE_EXISTING)
                .setWorkflowIdReusePolicy(WorkflowIdReusePolicy.WORKFLOW_ID_REUSE_POLICY_REJECT_DUPLICATE)
                .build());
        try {
            saga.start(request);
            return saga;
        } catch (WorkflowExecutionAlreadyStarted finishedBefore) {
            return client.newUntypedWorkflowStub(workflowId, Optional.empty(), Optional.of(workflowType));
        }
    }
}
