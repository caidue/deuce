package io.github.caidue.deuce.coaching.adapter.out.temporal;

import io.github.caidue.deuce.coaching.application.command.port.LessonRunner;
import io.github.caidue.deuce.coaching.application.saga.LessonRequest;
import io.temporal.api.enums.v1.WorkflowIdConflictPolicy;
import io.temporal.api.enums.v1.WorkflowIdReusePolicy;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowExecutionAlreadyStarted;
import io.temporal.client.WorkflowOptions;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/** Starts the LessonSaga workflow by name; the workflow id is the lesson, so a lesson's saga runs once. */
@ApplicationScoped
class TemporalLessonRunner implements LessonRunner {

    static final String LESSON_SAGA = "LessonSaga";

    private final WorkflowClient client;
    private final String taskQueue;

    TemporalLessonRunner(WorkflowClient client,
                         @ConfigProperty(name = "quarkus.temporal.worker.task-queue") String taskQueue) {
        this.client = client;
        this.taskQueue = taskQueue;
    }

    @Override
    public void start(LessonRequest request) {
        var saga = client.newUntypedWorkflowStub(LESSON_SAGA, WorkflowOptions.newBuilder()
                .setTaskQueue(taskQueue)
                .setWorkflowId("lesson-" + request.lessonId())
                .setWorkflowIdConflictPolicy(WorkflowIdConflictPolicy.WORKFLOW_ID_CONFLICT_POLICY_USE_EXISTING)
                .setWorkflowIdReusePolicy(WorkflowIdReusePolicy.WORKFLOW_ID_REUSE_POLICY_REJECT_DUPLICATE)
                .build());
        try {
            saga.start(request);
        } catch (WorkflowExecutionAlreadyStarted finishedBefore) {
            // The lesson's saga ran already; nothing to start.
        }
    }
}
