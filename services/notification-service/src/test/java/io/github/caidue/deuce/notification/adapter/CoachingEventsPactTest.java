package io.github.caidue.deuce.notification.adapter;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.hasItem;

import au.com.dius.pact.consumer.MessagePactBuilder;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.consumer.junit5.ProviderType;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.annotations.Pact;
import au.com.dius.pact.core.model.messaging.Message;
import au.com.dius.pact.core.model.messaging.MessagePact;
import io.github.caidue.deuce.notification.adapter.in.messaging.LessonBookedConsumer;
import io.github.caidue.deuce.notification.adapter.in.messaging.LessonCancelledConsumer;
import io.github.caidue.deuce.notification.adapter.in.messaging.LessonFailedConsumer;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven message contract (ADR 0008, ADR 0020): what notification-service reads from coaching-service's
 * events, fed through the real Kafka consumers. Writes contracts/pacts/notification-service-coaching-service-events.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "coaching-service-events", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V3)
class CoachingEventsPactTest {

    private static final String LESSON = "6a7b8c9d-0e1f-4a2b-8c3d-4e5f6a7b8c9d";

    @Inject
    LessonBookedConsumer booked;

    @Inject
    LessonFailedConsumer failed;

    @Inject
    LessonCancelledConsumer cancelled;

    private static PactDslJsonBody lesson(String player) {
        return new PactDslJsonBody().uuid("lessonId", LESSON).stringType("coachName", "Mila").stringValue("playerId", player)
                .stringMatcher("startsAt", BookingEventsPactTest.INSTANT, "2031-05-06T08:00:00Z");
    }

    @Pact(consumer = "notification-service")
    MessagePact lessonBooked(MessagePactBuilder builder) {
        return builder.expectsToReceive("a LessonBooked event")
                .withMetadata(Map.of("eventType", "LessonBooked.v1"))
                .withContent(lesson("pact-learner").stringType("courtId", "indoor-1").integerType("priceCents", 6000L))
                .toPact();
    }

    @Pact(consumer = "notification-service")
    MessagePact lessonFailed(MessagePactBuilder builder) {
        return builder.expectsToReceive("a LessonFailed event")
                .withMetadata(Map.of("eventType", "LessonFailed.v1"))
                .withContent(lesson("pact-declined").stringType("reason", "PAYMENT_DECLINED"))
                .toPact();
    }

    @Pact(consumer = "notification-service")
    MessagePact lessonCancelled(MessagePactBuilder builder) {
        return builder.expectsToReceive("a LessonCancelled event")
                .withMetadata(Map.of("eventType", "LessonCancelled.v1"))
                .withContent(lesson("pact-cancelling").integerType("refundCents", 6000L))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "lessonCancelled")
    void tellsThePlayerTheLessonIsCancelledAndRefunded(List<Message> messages) throws Exception {
        cancelled.onLessonCancelled(BookingEventsPactTest.record(messages.getFirst()));
        notified("pact-cancelling", "LESSON_CANCELLED");
    }

    @Test
    @PactTestFor(pactMethod = "lessonBooked")
    void tellsThePlayerTheLessonIsBooked(List<Message> messages) throws Exception {
        booked.onLessonBooked(BookingEventsPactTest.record(messages.getFirst()));
        notified("pact-learner", "LESSON_BOOKED");
    }

    @Test
    @PactTestFor(pactMethod = "lessonFailed")
    void tellsThePlayerWhyTheLessonFailed(List<Message> messages) throws Exception {
        failed.onLessonFailed(BookingEventsPactTest.record(messages.getFirst()));
        notified("pact-declined", "LESSON_FAILED");
    }

    private static void notified(String player, String kind) {
        given().queryParam("playerId", player).get("/notifications").then().statusCode(200)
                .body("kind", hasItem(kind)).body("lessonId", hasItem(LESSON));
    }
}
