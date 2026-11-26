package io.github.caidue.deuce.coaching.adapter.in.temporal;

import io.github.caidue.deuce.coaching.application.saga.LessonOutcome;
import io.github.caidue.deuce.coaching.application.saga.LessonRequest;
import io.temporal.workflow.WorkflowInterface;
import io.temporal.workflow.WorkflowMethod;

@WorkflowInterface
public interface LessonWorkflow {

    /** Workflow type name; TemporalLessonRunner starts it by this name. */
    String TYPE = "LessonSaga";

    @WorkflowMethod(name = TYPE)
    LessonOutcome run(LessonRequest request);
}
