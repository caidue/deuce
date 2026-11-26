package io.github.caidue.deuce.lib.sagatelemetry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import io.github.caidue.deuce.lib.sagatelemetry.SagaStep.Step;
import io.smallrye.reactive.messaging.kafka.api.OutgoingKafkaRecordMetadata;
import jakarta.transaction.Status;
import jakarta.transaction.Synchronization;
import jakarta.transaction.TransactionSynchronizationRegistry;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import org.eclipse.microprofile.reactive.messaging.Emitter;
import org.eclipse.microprofile.reactive.messaging.Message;
import org.junit.jupiter.api.Test;

class SagaTelemetryTest {

    private static final UUID SAGA = UUID.fromString("7b0e3c8e-2f43-4c55-9f6a-0d7e1f6f2b11");
    private static final Instant AT = Instant.parse("2026-11-26T10:00:00Z");

    private final RecordingEmitter emitter = new RecordingEmitter();
    private final FakeTransactions transactions = new FakeTransactions();
    private final ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private final SagaTelemetry telemetry = new SagaTelemetry(emitter, transactions, json, "payment-service");

    @Test
    void sendsOnlyAfterTheTransactionCommits() {
        transactions.status = Status.STATUS_ACTIVE;
        telemetry.record(SagaStep.of(SAGA, Step.CHARGE_SHARE, AT).forPlayer("ana", 600L));
        assertThat(emitter.sent).isEmpty();

        transactions.complete(Status.STATUS_COMMITTED);

        assertThat(emitter.sent).singleElement().satisfies(message -> {
            assertThat(message.getMetadata(OutgoingKafkaRecordMetadata.class))
                    .hasValueSatisfying(metadata -> assertThat(metadata.getKey()).isEqualTo(SAGA.toString()));
            assertThat(message.getPayload()).contains("\"service\":\"payment-service\"", "\"step\":\"CHARGE_SHARE\"",
                    "\"playerId\":\"ana\"", "\"occurredAt\":\"2026-11-26T10:00:00Z\"");
        });
    }

    @Test
    void sendsNothingWhenTheTransactionRollsBack() {
        transactions.status = Status.STATUS_ACTIVE;
        telemetry.record(SagaStep.of(SAGA, Step.RESERVE_QUOTA, AT));

        transactions.complete(Status.STATUS_ROLLEDBACK);

        assertThat(emitter.sent).isEmpty();
    }

    @Test
    void sendsRightAwayWithoutATransaction() {
        telemetry.record(SagaStep.of(SAGA, Step.HOLD_SLOT, AT).withSagaType("epic"));

        assertThat(emitter.sent).hasSize(1);
    }

    @Test
    void neverFailsTheCaller() {
        emitter.broken = true;
        assertThatCode(() -> telemetry.record(SagaStep.of(SAGA, Step.HOLD_SLOT, AT))).doesNotThrowAnyException();
    }

    @Test
    void writesTheContract() throws IOException {
        telemetry.record(SagaStep.of(SAGA, Step.REFUND_SHARE, AT).forPlayer("ben", 600L).because("PAYMENT_DECLINED")
                .withSagaType("anthology"));
        telemetry.record(SagaStep.of(SAGA, Step.CHARGE_SHARE, AT).forPlayer("ben", 600L).rejected("DECLINED"));

        Schema schema;
        try (InputStream in = Files.newInputStream(Path.of("../../contracts/events/lab/saga-step.v1.json"))) {
            schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_7).getSchema(in, InputFormat.JSON);
        }
        assertThat(emitter.sent).hasSize(2).allSatisfy(message ->
                assertThat(schema.validate(message.getPayload(), InputFormat.JSON)).isEmpty());
        assertThat(emitter.sent.getFirst().getPayload()).contains("\"compensation\":true");
        assertThat(emitter.sent.getLast().getPayload()).contains("\"compensation\":false", "\"outcome\":\"REJECTED\"");
    }

    private static final class RecordingEmitter implements Emitter<String> {
        final List<Message<String>> sent = new ArrayList<>();
        boolean broken;

        @Override
        public CompletionStage<Void> send(String payload) {
            send(Message.of(payload));
            return CompletableFuture.completedFuture(null);
        }

        @Override
        @SuppressWarnings("unchecked")
        public <M extends Message<? extends String>> void send(M message) {
            if (broken) {
                throw new IllegalStateException("buffer full");
            }
            sent.add((Message<String>) message);
        }

        @Override
        public void complete() {}

        @Override
        public void error(Exception e) {}

        @Override
        public boolean isCancelled() {
            return false;
        }

        @Override
        public boolean hasRequests() {
            return true;
        }
    }

    private static final class FakeTransactions implements TransactionSynchronizationRegistry {
        int status = Status.STATUS_NO_TRANSACTION;
        final List<Synchronization> synchronizations = new ArrayList<>();

        void complete(int outcome) {
            synchronizations.forEach(Synchronization::beforeCompletion);
            status = Status.STATUS_NO_TRANSACTION;
            synchronizations.forEach(s -> s.afterCompletion(outcome));
        }

        @Override
        public Object getTransactionKey() {
            return status == Status.STATUS_ACTIVE ? "tx" : null;
        }

        @Override
        public void putResource(Object key, Object value) {}

        @Override
        public Object getResource(Object key) {
            return null;
        }

        @Override
        public void registerInterposedSynchronization(Synchronization sync) {
            synchronizations.add(sync);
        }

        @Override
        public int getTransactionStatus() {
            return status;
        }

        @Override
        public void setRollbackOnly() {}

        @Override
        public boolean getRollbackOnly() {
            return false;
        }
    }
}
