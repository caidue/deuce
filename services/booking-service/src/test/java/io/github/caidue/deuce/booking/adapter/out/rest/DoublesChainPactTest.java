package io.github.caidue.deuce.booking.adapter.out.rest;

import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.dsl.PactDslJsonArray;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.booking.domain.BookingStatus;
import io.github.caidue.deuce.booking.domain.CourtId;
import io.github.caidue.deuce.booking.domain.PlayerId;
import io.github.caidue.deuce.booking.domain.Slot;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven contract (ADR 0008): booking-service starts the sync choreography (Phone Tag, Time Travel; ADR 0012)
 * at player-service and relies on a 200 with CONFIRMED, or FAILED and the reason. Writes
 * contracts/pacts/booking-service-player-service.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "player-service", port = "9102", pactVersion = PactSpecVersion.V3)
class DoublesChainPactTest {

    private static final UUID CONFIRMED = UUID.fromString("c1a1b2c3-0000-4000-8000-000000000001");
    private static final UUID REFUSED = UUID.fromString("c1a1b2c3-0000-4000-8000-000000000002");
    private static final Instant STARTS = Instant.parse("2030-06-03T08:00:00Z");
    private static final List<String> MEMBERS = List.of("pact-ana", "pact-ben", "pact-carla", "pact-dan");
    private static final List<String> WITH_GUS = List.of("pact-ana", "pact-ben", "pact-carla", "pact-gus");

    @Inject
    RestDoublesChain chain;

    private static Booking held(UUID id, List<String> players) {
        return Booking.restore(new BookingId(id), new Slot(new CourtId("clay-1"), STARTS), Booking.Kind.DOUBLES,
                players.stream().map(PlayerId::new).toList(), 2400, "phone-tag", BookingStatus.HELD, null,
                STARTS.minusSeconds(3600), 0);
    }

    private static PactDslJsonBody request(UUID id, List<String> players) {
        PactDslJsonBody body = new PactDslJsonBody().uuid("bookingId", id).stringValue("sagaType", "phone-tag")
                .stringValue("slotEndsAt", "2030-06-03T09:00:00Z");
        PactDslJsonArray ids = body.array("playerIds");
        players.forEach(ids::stringValue);
        PactDslJsonArray shares = ((PactDslJsonBody) ids.closeArray()).array("shares");
        players.forEach(p -> shares.object().stringValue("playerId", p).integerType("amountCents", 600).closeObject());
        return (PactDslJsonBody) shares.closeArray();
    }

    @Pact(consumer = "booking-service")
    RequestResponsePact confirmed(PactDslWithProvider builder) {
        return builder
                .given("players pact-ana, pact-ben, pact-carla and pact-dan are members")
                .uponReceiving("a chain for four members")
                .method("POST").path("/doubles-booking-chain")
                .headers(Map.of("Content-Type", "application/json"))
                .body(request(CONFIRMED, MEMBERS))
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().uuid("bookingId", CONFIRMED).stringValue("status", "CONFIRMED"))
                .toPact();
    }

    @Pact(consumer = "booking-service")
    RequestResponsePact refused(PactDslWithProvider builder) {
        return builder
                .given("players pact-ana, pact-ben, pact-carla are members and pact-gus has no membership")
                .uponReceiving("a chain with a player without membership")
                .method("POST").path("/doubles-booking-chain")
                .headers(Map.of("Content-Type", "application/json"))
                .body(request(REFUSED, WITH_GUS))
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().uuid("bookingId", REFUSED).stringValue("status", "FAILED")
                        .stringValue("failureReason", "QUOTA_REJECTED"))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "confirmed")
    void theChainConfirms() {
        assertThat(chain.start(held(CONFIRMED, MEMBERS)).confirmed()).isTrue();
    }

    @Test
    @PactTestFor(pactMethod = "refused")
    void theChainSaysWhyItRefused() {
        assertThat(chain.start(held(REFUSED, WITH_GUS)).failureReason()).contains("QUOTA_REJECTED");
    }
}
