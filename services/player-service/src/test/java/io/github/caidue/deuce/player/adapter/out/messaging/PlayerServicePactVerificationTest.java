package io.github.caidue.deuce.player.adapter.out.messaging;

import au.com.dius.pact.provider.MessageAndMetadata;
import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import io.github.caidue.deuce.player.domain.QuotaEvent.QuotaRejected;
import io.github.caidue.deuce.player.domain.QuotaEvent.QuotaReserved;
import io.github.caidue.deuce.player.domain.QuotaRejection;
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
 * Provider side of the message contracts on player.events (ADR 0008): every message a consumer expects from player-service is
 * produced here by the real outbox mapping, as Debezium would publish it (payload as value, type as eventType).
 */
@QuarkusTest
@Provider("player-service-events")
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

    @PactVerifyProvider("a QuotaReserved event of the Fantasy Fiction saga")
    MessageAndMetadata quotaReservedFantasyFiction() {
        return message(new QuotaReserved(UUID.randomUUID(), "fantasy-fiction", List.of("ana", "ben", "carla", "dan"),
                Instant.now()));
    }

    @PactVerifyProvider("a QuotaRejected event of the Anthology saga")
    MessageAndMetadata quotaRejected() {
        return message(new QuotaRejected(UUID.randomUUID(), "anthology",
                new QuotaRejection("dan", QuotaRejection.Reason.NO_MEMBERSHIP), Instant.now()));
    }

    @PactVerifyProvider("a QuotaRejected event of the Fantasy Fiction saga")
    MessageAndMetadata quotaRejectedFantasyFiction() {
        return message(new QuotaRejected(UUID.randomUUID(), "fantasy-fiction",
                new QuotaRejection("dan", QuotaRejection.Reason.NO_MEMBERSHIP), Instant.now()));
    }

    private MessageAndMetadata message(io.github.caidue.deuce.player.domain.QuotaEvent event) {
        PlayerOutboxEvent row = publisher.toOutboxEvent(event);
        return new MessageAndMetadata(row.payload().toString().getBytes(StandardCharsets.UTF_8),
                Map.of("eventType", row.getType()));
    }
}
