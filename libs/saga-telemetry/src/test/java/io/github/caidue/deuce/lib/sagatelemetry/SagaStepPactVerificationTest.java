package io.github.caidue.deuce.lib.sagatelemetry;

import au.com.dius.pact.provider.MessageAndMetadata;
import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.github.caidue.deuce.lib.sagatelemetry.SagaStep.Step;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Provider side of the telemetry contract on lab.saga-steps (ADR 0008, ADR 0011): the step lab-service expects, as
 * this library sends it for every participant.
 */
@Provider("saga-telemetry")
@PactFolder("../../contracts/pacts")
class SagaStepPactVerificationTest {

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new MessageTestTarget());
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursTheConsumersContract(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @PactVerifyProvider("a rejected CHARGE_SHARE step")
    MessageAndMetadata rejectedCharge() {
        SagaTelemetryTest.RecordingEmitter emitter = new SagaTelemetryTest.RecordingEmitter();
        ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        new SagaTelemetry(emitter, new SagaTelemetryTest.FakeTransactions(), json, "payment-service")
                .record(SagaStep.of(UUID.randomUUID(), Step.CHARGE_SHARE, Instant.now()).withSagaType("epic")
                        .forPlayer("carla", 600L).rejected("DECLINED"));
        return new MessageAndMetadata(emitter.sent.getFirst().getPayload().getBytes(StandardCharsets.UTF_8), Map.of());
    }

    @PactVerifyProvider("a PAY_OUT step of a lesson")
    MessageAndMetadata lessonPayout() {
        SagaTelemetryTest.RecordingEmitter emitter = new SagaTelemetryTest.RecordingEmitter();
        ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        new SagaTelemetry(emitter, new SagaTelemetryTest.FakeTransactions(), json, "coaching-service")
                .record(SagaStep.of(UUID.randomUUID(), Step.PAY_OUT, Instant.now()).withSagaType("lesson")
                        .forPlayer("coach:mila", 4500L));
        return new MessageAndMetadata(emitter.sent.getFirst().getPayload().getBytes(StandardCharsets.UTF_8), Map.of());
    }
}
