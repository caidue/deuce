package io.github.caidue.deuce.lib.sagatelemetry;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.sagatelemetry.contract.SagaStepV1;
import io.smallrye.reactive.messaging.kafka.api.OutgoingKafkaRecordMetadata;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Status;
import jakarta.transaction.Synchronization;
import jakarta.transaction.TransactionSynchronizationRegistry;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Emitter;
import org.eclipse.microprofile.reactive.messaging.Message;
import org.eclipse.microprofile.reactive.messaging.OnOverflow;
import org.jboss.logging.Logger;

/**
 * Reports saga steps to {@code lab.saga-steps} (ADR 0011).
 *
 * <ul>
 *   <li>Inside a transaction the step is sent after the commit, and not at all on rollback, so the lab never sees
 *       a step that did not happen. Without a transaction it is sent right away.</li>
 *   <li>Best effort: it never throws and never waits for Kafka. A step that cannot be sent is logged and lost.
 *       That is fine for telemetry, and wrong for business events (those go through the outbox).</li>
 * </ul>
 */
@ApplicationScoped
public class SagaTelemetry {

    private static final Logger LOG = Logger.getLogger(SagaTelemetry.class);

    private final Emitter<String> emitter;
    private final TransactionSynchronizationRegistry transactions;
    private final ObjectMapper json;
    private final String service;

    @Inject
    public SagaTelemetry(@Channel("saga-steps") @OnOverflow(value = OnOverflow.Strategy.BUFFER, bufferSize = 1024)
                         Emitter<String> emitter,
                         TransactionSynchronizationRegistry transactions, ObjectMapper json,
                         @ConfigProperty(name = "quarkus.application.name") String service) {
        this.emitter = emitter;
        this.transactions = transactions;
        this.json = json;
        this.service = service;
    }

    public void record(SagaStep step) {
        try {
            if (transactions.getTransactionStatus() == Status.STATUS_ACTIVE) {
                transactions.registerInterposedSynchronization(new AfterCommit(step));
            } else {
                send(step);
            }
        } catch (RuntimeException e) {
            LOG.warnf(e, "Saga step %s of saga %s not reported", step.step(), step.sagaId());
        }
    }

    private void send(SagaStep step) {
        try {
            String value = json.writeValueAsString(toContract(step));
            emitter.send(Message.of(value)
                    .addMetadata(OutgoingKafkaRecordMetadata.<String>builder().withKey(step.sagaId().toString()).build())
                    .withNack(failure -> {
                        LOG.warnf("Saga step %s of saga %s lost: %s", step.step(), step.sagaId(), failure.getMessage());
                        return CompletableFuture.completedFuture(null);
                    }));
        } catch (JsonProcessingException | RuntimeException e) {
            LOG.warnf(e, "Saga step %s of saga %s not reported", step.step(), step.sagaId());
        }
    }

    private SagaStepV1 toContract(SagaStep step) {
        return new SagaStepV1()
                .withStepId(UUID.randomUUID())
                .withSagaId(step.sagaId())
                .withSagaType(step.sagaType())
                .withService(service)
                .withStep(SagaStepV1.Step.fromValue(step.step().name()))
                .withCompensation(step.step().compensation())
                .withOutcome(SagaStepV1.Outcome.fromValue(step.outcome().name()))
                .withReason(step.reason())
                .withPlayerId(step.playerId())
                .withAmountCents(step.amountCents())
                .withOccurredAt(step.occurredAt());
    }

    private final class AfterCommit implements Synchronization {

        private final SagaStep step;

        private AfterCommit(SagaStep step) {
            this.step = step;
        }

        @Override
        public void beforeCompletion() {
            // nothing to do before the commit
        }

        @Override
        public void afterCompletion(int status) {
            if (status == Status.STATUS_COMMITTED) {
                send(step);
            }
        }
    }
}
