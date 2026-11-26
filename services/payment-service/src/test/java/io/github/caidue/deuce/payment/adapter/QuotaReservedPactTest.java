package io.github.caidue.deuce.payment.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.MessagePactBuilder;
import au.com.dius.pact.consumer.dsl.PactDslJsonRootValue;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.consumer.junit5.ProviderType;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.annotations.Pact;
import au.com.dius.pact.core.model.messaging.Message;
import au.com.dius.pact.core.model.messaging.MessagePact;
import io.github.caidue.deuce.payment.adapter.in.messaging.QuotaReservedConsumer;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.apache.kafka.common.header.internals.RecordHeaders;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven message contract (ADR 0008): what payment-service reads from player-service's QuotaReserved
 * event in the Anthology saga, fed through the real Kafka consumer (inbox included). Writes
 * contracts/pacts/payment-service-player-service-events.json, which player-service verifies against its outbox mapping.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "player-service-events", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V3)
class QuotaReservedPactTest {

    @Inject
    QuotaReservedConsumer consumer;

    @Inject
    DataSource dataSource;

    @Pact(consumer = "payment-service")
    MessagePact quotaReserved(MessagePactBuilder builder) {
        return builder
                .expectsToReceive("a QuotaReserved event of the Anthology saga")
                .withMetadata(Map.of("eventType", "QuotaReserved.v1"))
                .withContent(new PactDslJsonBody()
                        .uuid("bookingId", "3b8d1f0a-6c2e-4f7a-8d9b-1e2f3a4b5c6d")   // fixed example: stable pact file
                        .stringValue("sagaType", "anthology")
                        .minArrayLike("playerIds", 1, PactDslJsonRootValue.stringType("ana"), 4)
                        .stringMatcher("occurredAt", "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z",
                                "2026-11-25T10:00:00.123456Z"))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "quotaReserved")
    void recordsThatQuotaIsReserved(List<Message> messages) throws Exception {
        Message message = messages.getFirst();
        String bookingId = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(message.contentsAsString()).get("bookingId").asText();
        RecordHeaders headers = new RecordHeaders(List.of(
                new RecordHeader("id", UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8)),
                new RecordHeader("eventType", ((String) message.getMetadata().get("eventType")).getBytes(StandardCharsets.UTF_8))));

        consumer.on(new ConsumerRecord<>("player.events", 0, 0, 0L, org.apache.kafka.common.record.TimestampType.CREATE_TIME,
                0, 0, bookingId, message.contentsAsString(), headers, java.util.Optional.empty()));

        assertThat(quotaReservedFor(bookingId)).isTrue();
    }

    private boolean quotaReservedFor(String bookingId) throws Exception {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT quota_reserved FROM payment_intent WHERE booking_id = ?")) {
            statement.setObject(1, UUID.fromString(bookingId));
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() && rows.getBoolean(1);
            }
        }
    }
}
