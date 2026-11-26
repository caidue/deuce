package io.github.caidue.deuce.player.adapter.out.messaging;

import au.com.dius.pact.provider.MessageAndMetadata;
import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Consumer;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import io.github.caidue.deuce.player.domain.QuotaEvent.QuotaReserved;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Provider side of the message contracts (ADR 0008): every message a consumer expects from player-service is
 * produced here by the real outbox mapping, as Debezium would publish it (payload as value, type as eventType).
 */
@QuarkusTest
@Provider("player-service")
@Consumer("payment-service")   // message pact; lab-service's HTTP pact is verified by PlayerServiceHttpPactVerificationTest
@PactFolder("../../contracts/pacts")
class PlayerServicePactVerificationTest {

    @Inject
    OutboxQuotaEventPublisher publisher;

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new MessageTestTarget());
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursTheConsumersContract(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @PactVerifyProvider("a QuotaReserved event of the Anthology saga")
    MessageAndMetadata quotaReserved() {
        PlayerOutboxEvent row = publisher.toOutboxEvent(new QuotaReserved(UUID.randomUUID(), "anthology",
                List.of("ana", "ben", "carla", "dan"), Instant.now()));
        return new MessageAndMetadata(row.payload().toString().getBytes(StandardCharsets.UTF_8),
                Map.of("eventType", row.getType()));
    }
}
