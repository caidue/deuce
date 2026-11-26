package io.github.caidue.deuce.coaching.adapter.in.temporal;

import io.github.caidue.deuce.coaching.application.saga.CancellationRequest;
import io.github.caidue.deuce.coaching.application.saga.LessonOutcome;
import io.temporal.workflow.WorkflowInterface;
import io.temporal.workflow.WorkflowMethod;

@WorkflowInterface
public interface LessonCancellationWorkflow {

    /** Workflow type name; TemporalLessonRunner starts it by this name. */
    String TYPE = "LessonCancellation";

    @WorkflowMethod(name = TYPE)
    LessonOutcome run(CancellationRequest request);
}
