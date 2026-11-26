package io.github.caidue.deuce.orchestrator.adapter.in.messaging;

import io.github.caidue.deuce.orchestrator.application.command.port.SagaSignals;
import io.github.caidue.deuce.orchestrator.application.saga.Reply;
import io.quarkus.test.Mock;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/** Records the answers the consumer forwards, instead of signalling Temporal (no Quarkus test needs real signals). */
@Mock
@ApplicationScoped
class RecordingSagaSignals implements SagaSignals {

    private final List<String> forwarded = new CopyOnWriteArrayList<>();

    @Override
    public void reply(String sagaType, UUID bookingId, Reply reply) {
        forwarded.add("%s %s %s %s".formatted(sagaType, bookingId, reply.type(), reply.reason()));
    }

    /** Methods, not the field: a test reaches the bean through its client proxy. */
    List<String> forwarded() {
        return List.copyOf(forwarded);
    }

    void clear() {
        forwarded.clear();
    }
}
