package io.github.caidue.deuce.orchestrator.adapter.out.messaging;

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
import io.github.caidue.deuce.orchestrator.adapter.out.messaging.KafkaParticipantCommands.Outgoing;
import io.github.caidue.deuce.orchestrator.application.saga.AsyncSagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.ParticipantCommand;
import io.github.caidue.deuce.orchestrator.application.saga.ShareDue;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Provider side of the command contracts (ADR 0008, ADR 0012): every command a participant expects from
 * saga-orchestrator, produced by the same mapping KafkaParticipantCommands sends.
 */
@Provider("saga-orchestrator-commands")
@PactFolder("../../contracts/pacts")
class SagaOrchestratorPactVerificationTest {

    private static final ObjectMapper JSON = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private static final List<String> PLAYERS = List.of("ana", "ben", "carla", "dan");

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new MessageTestTarget());
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursTheConsumersContract(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @PactVerifyProvider("a ReserveQuota command")
    MessageAndMetadata reserveQuota() throws Exception {
        return message(ParticipantCommand.RESERVE_QUOTA, "fantasy-fiction");
    }

    @PactVerifyProvider("a ChargeShares command")
    MessageAndMetadata chargeShares() throws Exception {
        return message(ParticipantCommand.CHARGE_SHARES, "parallel");
    }

    @PactVerifyProvider("a ConfirmBooking command")
    MessageAndMetadata confirmBooking() throws Exception {
        return message(ParticipantCommand.CONFIRM_BOOKING, "fantasy-fiction");
    }

    @PactVerifyProvider("a ReleaseQuota command")
    MessageAndMetadata releaseQuota() throws Exception {
        return message(ParticipantCommand.RELEASE_QUOTA, "fantasy-fiction");
    }

    @PactVerifyProvider("a RefundBooking command")
    MessageAndMetadata refundBooking() throws Exception {
        return message(ParticipantCommand.REFUND_BOOKING, "parallel");
    }

    @PactVerifyProvider("a FailBooking command")
    MessageAndMetadata failBooking() throws Exception {
        return message(ParticipantCommand.FAIL_BOOKING, "fantasy-fiction", "PAYMENT_DECLINED");
    }

    private static MessageAndMetadata message(ParticipantCommand command, String sagaType) throws Exception {
        return message(command, sagaType, null);
    }

    private static MessageAndMetadata message(ParticipantCommand command, String sagaType, String reason)
            throws Exception {
        AsyncSagaRequest request = new AsyncSagaRequest(UUID.randomUUID(), sagaType, PLAYERS,
                Instant.parse("2030-06-03T09:00:00Z"), PLAYERS.stream().map(p -> new ShareDue(p, 600)).toList());
        Outgoing outgoing = KafkaParticipantCommands.outgoing(command, request, reason, Instant.now());
        return new MessageAndMetadata(JSON.writeValueAsString(outgoing.payload()).getBytes(StandardCharsets.UTF_8),
                Map.of("eventType", outgoing.type()));
    }
}
