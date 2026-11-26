package io.github.caidue.deuce.orchestrator.adapter.in.temporal;

import io.github.caidue.deuce.orchestrator.application.saga.AsyncSaga;
import io.github.caidue.deuce.orchestrator.application.saga.AsyncSagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.AsyncSteps;
import io.github.caidue.deuce.orchestrator.application.saga.ParticipantCommand;
import io.github.caidue.deuce.orchestrator.application.saga.Reply;
import io.github.caidue.deuce.orchestrator.application.saga.SagaOutcome;
import io.quarkiverse.temporal.TemporalActivityStub;
import io.temporal.workflow.Workflow;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Runs {@link AsyncSaga} durably: sending a command is an activity (retried until Kafka has it), and the
 * participants' answers arrive as signals, kept until the saga asks for them. Answers may come before the saga waits
 * for them, and twice; the first one counts.
 */
public class AsyncSagaWorkflowImpl implements AsyncSagaWorkflow {

    /** How long the saga waits for each answer before it compensates. */
    static final Duration ANSWER_TIMEOUT = Duration.ofSeconds(60);

    @TemporalActivityStub(startToCloseTimeout = "10s", retryInitialInterval = "1s", retryMaximumInterval = "10s")
    CommandActivities activities;

    private final Map<String, String> answers = new HashMap<>();
    private AsyncSagaRequest request;

    @Override
    public SagaOutcome run(AsyncSagaRequest sagaRequest) {
        this.request = sagaRequest;
        return new AsyncSaga(new SignalledSteps(), ANSWER_TIMEOUT).run(sagaRequest);
    }

    @Override
    public void reply(String type, String reason) {
        answers.putIfAbsent(type, reason == null ? "" : reason);
    }

    private final class SignalledSteps implements AsyncSteps {

        @Override
        public void send(ParticipantCommand command, String reason) {
            activities.send(command, request, reason);
        }

        @Override
        public Optional<Reply> await(Set<String> types, Duration timeout) {
            Workflow.await(timeout, () -> types.stream().anyMatch(answers::containsKey));
            return types.stream().filter(answers::containsKey).findFirst()
                    .map(type -> new Reply(type, answers.get(type).isEmpty() ? null : answers.get(type)));
        }
    }
}
