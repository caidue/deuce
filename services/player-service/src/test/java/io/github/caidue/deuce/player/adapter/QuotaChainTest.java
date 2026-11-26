package io.github.caidue.deuce.player.adapter;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** player-service's link in the sync choreography (ADR 0012), with payment-service faked. */
@QuarkusTest
class QuotaChainTest {

    private static ValidatableResponse chain(UUID booking, List<String> players) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("bookingId", booking.toString(), "sagaType", "phone-tag", "playerIds", players,
                        "slotEndsAt", Instant.now().plusSeconds(86_400).toString(),
                        "shares", players.stream().map(p -> Map.of("playerId", p, "amountCents", 600)).toList()))
                .post("/doubles-booking-chain").then();
    }

    @Test
    void reservesAndKeepsTheQuotaWhenTheRestConfirms() {
        UUID booking = UUID.randomUUID();
        chain(booking, TestPlayers.members(4)).statusCode(200).body("status", equalTo("CONFIRMED"));
        given().get("/quota-reservations/" + booking).then().statusCode(200);
    }

    @Test
    void releasesTheQuotaWhenTheRestRefuses() {
        FakePaymentChain.NEXT_REFUSAL.set("PAYMENT_DECLINED");
        UUID booking = UUID.randomUUID();
        chain(booking, TestPlayers.members(4)).statusCode(200).body("status", equalTo("FAILED"))
                .body("failureReason", equalTo("PAYMENT_DECLINED"));
        given().get("/quota-reservations/" + booking).then().statusCode(404);
    }

    @Test
    void refusesWithoutCallingOnWhenAPlayerMayNotBook() {
        List<String> players = new java.util.ArrayList<>(TestPlayers.members(3));
        players.add(TestPlayers.register("NONE"));
        chain(UUID.randomUUID(), players).statusCode(200).body("status", equalTo("FAILED"))
                .body("failureReason", equalTo("QUOTA_REJECTED"));
    }
}
