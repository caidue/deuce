package io.github.caidue.deuce.payment.adapter;

import static io.github.caidue.deuce.payment.adapter.ChargesApiTest.faults;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** payment-service's link in the sync choreography (ADR 0012), with booking-service's confirmation faked. */
@QuarkusTest
class PaymentChainTest {

    private static ValidatableResponse chain(UUID booking, List<String> players) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("bookingId", booking.toString(), "sagaType", "phone-tag",
                        "shares", players.stream().map(p -> Map.of("playerId", p, "amountCents", 600)).toList()))
                .post("/doubles-booking-chain").then();
    }

    @AfterEach
    void noFaults() {
        faults(List.of(), 0);
    }

    @Test
    void chargesEveryShareAndHasTheBookingConfirmed() {
        UUID booking = UUID.randomUUID();
        chain(booking, List.of("ana", "ben")).statusCode(200).body("status", equalTo("CONFIRMED"));
        given().queryParam("bookingId", booking.toString()).get("/charges").then()
                .body("status", contains("CAPTURED", "CAPTURED"));
    }

    @Test
    void refundsWhenAShareIsDeclined() {
        faults(List.of("ben"), 0);
        UUID booking = UUID.randomUUID();
        chain(booking, List.of("ana", "ben", "carla")).statusCode(200).body("status", equalTo("FAILED"))
                .body("failureReason", equalTo("PAYMENT_DECLINED"));
        given().queryParam("bookingId", booking.toString()).get("/charges").then()
                .body("status", contains("REFUNDED", "DECLINED"));
    }

    @Test
    void refundsWhenTheBookingCannotBeConfirmed() {
        FakeBookingChain.NEXT_REFUSAL.set("HOLD_EXPIRED");
        UUID booking = UUID.randomUUID();
        chain(booking, List.of("ana", "ben")).statusCode(200).body("failureReason", equalTo("HOLD_EXPIRED"));
        given().queryParam("bookingId", booking.toString()).get("/charges").then()
                .body("status", contains("REFUNDED", "REFUNDED"));
    }
}
