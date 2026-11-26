package io.github.caidue.deuce.booking.adapter;

import static io.github.caidue.deuce.booking.adapter.PactRecords.hold;
import static io.github.caidue.deuce.booking.adapter.PactRecords.record;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

import au.com.dius.pact.consumer.MessagePactBuilder;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.consumer.junit5.ProviderType;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.annotations.Pact;
import au.com.dius.pact.core.model.messaging.Message;
import au.com.dius.pact.core.model.messaging.MessagePact;
import io.github.caidue.deuce.booking.adapter.in.messaging.PaymentsCompletedConsumer;
import io.github.caidue.deuce.booking.adapter.in.messaging.PaymentsFailedConsumer;
import io.github.caidue.deuce.booking.adapter.in.messaging.QuotaRejectedConsumer;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven message contracts (ADR 0008): what booking-service reads from the participants' answers in the
 * Anthology choreography (ADR 0010), fed through the real Kafka consumers. Writes
 * contracts/pacts/booking-service-player-service-events.json and booking-service-payment-service-events.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V3)
class ParticipantEventsPactTest {

    private static final String REJECTED = "c3d4e5f6-0000-4000-8000-000000000001";
    private static final String COMPLETED = "c3d4e5f6-0000-4000-8000-000000000002";
    private static final String FAILED = "c3d4e5f6-0000-4000-8000-000000000003";

    @Inject
    QuotaRejectedConsumer quotaRejected;

    @Inject
    PaymentsCompletedConsumer paymentsCompleted;

    @Inject
    PaymentsFailedConsumer paymentsFailed;

    @Pact(consumer = "booking-service", provider = "player-service-events")
    MessagePact quotaRejected(MessagePactBuilder builder) {
        return builder.expectsToReceive("a QuotaRejected event of the Anthology saga")
                .withMetadata(Map.of("eventType", "QuotaRejected.v1"))
                .withContent(new PactDslJsonBody().uuid("bookingId", REJECTED).stringValue("sagaType", "anthology"))
                .toPact();
    }

    @Pact(consumer = "booking-service", provider = "payment-service-events")
    MessagePact paymentsCompleted(MessagePactBuilder builder) {
        return builder.expectsToReceive("a PaymentsCompleted event of the Anthology saga")
                .withMetadata(Map.of("eventType", "PaymentsCompleted.v1"))
                .withContent(new PactDslJsonBody().uuid("bookingId", COMPLETED).stringValue("sagaType", "anthology"))
                .toPact();
    }

    @Pact(consumer = "booking-service", provider = "payment-service-events")
    MessagePact paymentsFailed(MessagePactBuilder builder) {
        return builder.expectsToReceive("a PaymentsFailed event of the Anthology saga")
                .withMetadata(Map.of("eventType", "PaymentsFailed.v1"))
                .withContent(new PactDslJsonBody().uuid("bookingId", FAILED).stringValue("sagaType", "anthology"))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "quotaRejected", providerName = "player-service-events")
    void failsTheBookingWhenAPlayerMayNotBook(List<Message> messages) throws Exception {
        hold(REJECTED, "anthology", "clay-1", "2030-07-01T08:00:00Z");

        quotaRejected.on(record("player.events", messages.getFirst().contentsAsString(),
                messages.getFirst().getMetadata().get("eventType")));

        given().get("/doubles-bookings/" + REJECTED).then().body("status", equalTo("FAILED"));
    }

    @Test
    @PactTestFor(pactMethod = "paymentsCompleted", providerName = "payment-service-events")
    void confirmsTheBookingWhenEveryonePaid(List<Message> messages) throws Exception {
        hold(COMPLETED, "anthology", "clay-2", "2030-07-01T08:00:00Z");

        paymentsCompleted.on(record("payment.events", messages.getFirst().contentsAsString(),
                messages.getFirst().getMetadata().get("eventType")));

        given().get("/doubles-bookings/" + COMPLETED).then().body("status", equalTo("CONFIRMED"));
    }

    @Test
    @PactTestFor(pactMethod = "paymentsFailed", providerName = "payment-service-events")
    void failsTheBookingWhenAPaymentFailed(List<Message> messages) throws Exception {
        hold(FAILED, "anthology", "padel-1", "2030-07-01T08:00:00Z");

        paymentsFailed.on(record("payment.events", messages.getFirst().contentsAsString(),
                messages.getFirst().getMetadata().get("eventType")));

        given().get("/doubles-bookings/" + FAILED).then().body("status", equalTo("FAILED"));
    }
}
