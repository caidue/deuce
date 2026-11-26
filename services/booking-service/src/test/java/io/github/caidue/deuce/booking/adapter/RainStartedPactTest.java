package io.github.caidue.deuce.booking.adapter;

import static io.github.caidue.deuce.booking.adapter.PactRecords.INSTANT;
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
import io.github.caidue.deuce.booking.adapter.in.messaging.RainStartedConsumer;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven message contract (ADR 0008): what booking-service reads from weather-service's RainStarted (ADR
 * 0013), fed through the real Kafka consumer. Writes contracts/pacts/booking-service-weather-service-events.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "weather-service-events", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V3)
class RainStartedPactTest {

    @Inject
    RainStartedConsumer consumer;

    @Pact(consumer = "booking-service")
    MessagePact rainStarted(MessagePactBuilder builder) {
        return builder.expectsToReceive("a RainStarted event")
                .withMetadata(Map.of("eventType", "RainStarted.v1"))
                .withContent(new PactDslJsonBody().stringMatcher("startsAt", INSTANT, "2030-07-02T07:00:00Z")
                        .stringMatcher("endsAt", INSTANT, "2030-07-02T09:00:00Z"))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "rainStarted")
    void refusesOutdoorCourtsInTheRain(List<Message> messages) throws Exception {
        consumer.on(record("weather.events", messages.getFirst().contentsAsString(),
                messages.getFirst().getMetadata().get("eventType")));

        given().contentType(ContentType.JSON)
                .body(Map.of("courtId", "clay-1", "startsAt", "2030-07-02T08:00:00Z", "playerId", "pact-rain"))
                .post("/bookings").then().statusCode(409).body("type", equalTo("RAINING"));
    }
}
