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
import io.github.caidue.deuce.notification.adapter.in.messaging.TournamentEntryChangedConsumer;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven message contract (ADR 0008, ADR 0017): what notification-service reads from tournament-service's
 * events, fed through the real Kafka consumer. Writes contracts/pacts/notification-service-tournament-service-events.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "tournament-service-events", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V3)
class TournamentEventsPactTest {

    private static final String TOURNAMENT = "5a6b7c8d-9e0f-4a1b-8c2d-3e4f5a6b7c8d";

    @Inject
    TournamentEntryChangedConsumer consumer;

    private static PactDslJsonBody change(String player, String status, String reason) {
        return new PactDslJsonBody().uuid("tournamentId", TOURNAMENT).stringType("tournamentName", "Club Cup")
                .stringValue("playerId", player).stringValue("status", status).stringValue("reason", reason);
    }

    @Pact(consumer = "notification-service")
    MessagePact movedToWaitlist(MessagePactBuilder builder) {
        return builder.expectsToReceive("a TournamentEntryChanged event for a player moved to the waitlist")
                .withMetadata(Map.of("eventType", "TournamentEntryChanged.v1"))
                .withContent(change("pact-bumped", "WAITLISTED", "MOVED_TO_WAITLIST").integerType("position", 1))
                .toPact();
    }

    @Pact(consumer = "notification-service")
    MessagePact withdrawn(MessagePactBuilder builder) {
        return builder.expectsToReceive("a TournamentEntryChanged event for a withdrawal")
                .withMetadata(Map.of("eventType", "TournamentEntryChanged.v1"))
                .withContent(change("pact-withdrawn", "WITHDRAWN", "WITHDRAWN"))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "movedToWaitlist")
    void tellsThePlayerTheyAreOnTheWaitlistNow(List<Message> messages) throws Exception {
        consumer.onTournamentEntryChanged(BookingEventsPactTest.record(messages.getFirst()));
        notified("pact-bumped");
    }

    @Test
    @PactTestFor(pactMethod = "withdrawn")
    void confirmsAWithdrawal(List<Message> messages) throws Exception {
        consumer.onTournamentEntryChanged(BookingEventsPactTest.record(messages.getFirst()));
        notified("pact-withdrawn");
    }

    private static void notified(String player) {
        given().queryParam("playerId", player).get("/notifications").then().statusCode(200)
                .body("kind", hasItem("TOURNAMENT_ENTRY")).body("tournamentId", hasItem(TOURNAMENT));
    }
}
