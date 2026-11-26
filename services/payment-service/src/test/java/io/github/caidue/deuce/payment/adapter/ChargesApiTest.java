package io.github.caidue.deuce.payment.adapter;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
class ChargesApiTest {

    static ValidatableResponse charge(UUID booking, String player, String key) {
        return given().contentType(ContentType.JSON).header("Idempotency-Key", key)
                .body(Map.of("bookingId", booking.toString(), "playerId", player, "amountCents", 600))
                .post("/charges").then();
    }

    static void faults(List<String> declined, int delayMillis) {
        given().contentType(ContentType.JSON).body(Map.of("declinedPlayers", declined, "delayMillis", delayMillis))
                .put("/psp/faults").then().statusCode(204);
    }

    @AfterEach
    void noFaults() {
        faults(List.of(), 0);
    }

    @Test
    void aRetriedChargeIsCapturedOnce() {
        UUID booking = UUID.randomUUID();
        String id = charge(booking, "ana", booking + ":ana").statusCode(200)
                .body("status", equalTo("CAPTURED")).extract().path("id");

        charge(booking, "ana", booking + ":ana").statusCode(200).body("id", equalTo(id));
        given().queryParam("bookingId", booking.toString()).get("/charges").then().body("$", hasSize(1));
        try (SagaStepsProbe steps = new SagaStepsProbe()) {
            steps.awaitExactly(booking, "CHARGE_SHARE");
        }
    }

    @Test
    void declinedChargesAnswer402() {
        faults(List.of("broke"), 0);
        UUID booking = UUID.randomUUID();

        charge(booking, "broke", booking + ":broke").statusCode(402)
                .contentType("application/problem+json").body("type", equalTo("PAYMENT_DECLINED"));
        given().queryParam("bookingId", booking.toString()).get("/charges").then()
                .body("status", contains("DECLINED"));
        try (SagaStepsProbe steps = new SagaStepsProbe()) {
            steps.awaitExactly(booking, "CHARGE_SHARE:REJECTED");
        }
    }

    @Test
    void refundsEveryCapturedChargeOnce() {
        UUID booking = UUID.randomUUID();
        charge(booking, "ana", booking + ":ana").statusCode(200);
        charge(booking, "ben", booking + ":ben").statusCode(200);

        given().contentType(ContentType.JSON).body(Map.of("bookingId", booking.toString())).post("/refunds")
                .then().statusCode(200).body("refundedCharges", equalTo(2));
        given().contentType(ContentType.JSON).body(Map.of("bookingId", booking.toString())).post("/refunds")
                .then().statusCode(200).body("refundedCharges", equalTo(0));
        given().queryParam("bookingId", booking.toString()).get("/charges").then()
                .body("status", contains("REFUNDED", "REFUNDED"));
        try (SagaStepsProbe steps = new SagaStepsProbe()) {
            steps.awaitExactly(booking, "CHARGE_SHARE", "CHARGE_SHARE", "REFUND_SHARE", "REFUND_SHARE");
        }
    }

    @Test
    void faultsCanBeReadBack() {
        faults(List.of("x"), 25);
        given().get("/psp/faults").then().body("declinedPlayers", contains("x")).body("delayMillis", equalTo(25));
    }

    @Test
    void requiresAnIdempotencyKey() {
        given().contentType(ContentType.JSON)
                .body(Map.of("bookingId", UUID.randomUUID().toString(), "playerId", "ana", "amountCents", 600))
                .post("/charges").then().statusCode(400);
    }
}
