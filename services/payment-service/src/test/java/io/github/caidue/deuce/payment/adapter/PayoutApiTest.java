package io.github.caidue.deuce.payment.adapter;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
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

/** Payouts (ADR 0018): never declined, retried with the same key until the provider reaches the payee. */
@QuarkusTest
class PayoutApiTest {

    @AfterEach
    void noFaults() {
        faults(List.of());
    }

    @Test
    void aRetriedPayoutIsPaidOnce() {
        UUID lesson = UUID.randomUUID();
        String key = "payout:" + lesson + ":coach:mila";

        String first = payOut(key, lesson, "coach:mila", 4500).statusCode(200).body("status", equalTo("PAID"))
                .extract().path("id");
        payOut(key, lesson, "coach:mila", 4500).statusCode(200).body("id", equalTo(first));
        payOut("payout:" + lesson + ":club", lesson, "club", 1500).statusCode(200);

        given().queryParam("reference", lesson.toString()).get("/payouts").then().statusCode(200)
                .body("$", hasSize(2)).body("payee", containsInAnyOrder("coach:mila", "club"))
                .body("amountCents", containsInAnyOrder(4500, 1500));
    }

    @Test
    void anUnreachablePayeeFailsUntilTheProviderReachesThemAgain() {
        UUID lesson = UUID.randomUUID();
        String payee = "coach:" + UUID.randomUUID();
        faults(List.of(payee));
        given().get("/psp/faults").then().body("unreachablePayees", contains(payee));

        payOut("payout:" + lesson, lesson, payee, 4500).statusCode(503)
                .contentType("application/problem+json").body("type", equalTo("PAYEE_UNREACHABLE"));
        given().queryParam("reference", lesson.toString()).get("/payouts").then().body("$", hasSize(0));

        faults(List.of());
        payOut("payout:" + lesson, lesson, payee, 4500).statusCode(200);
        given().queryParam("reference", lesson.toString()).get("/payouts").then().body("$", hasSize(1));
    }

    private static ValidatableResponse payOut(String key, UUID reference, String payee, long amountCents) {
        return given().header("Idempotency-Key", key).contentType(ContentType.JSON)
                .body(Map.of("reference", reference.toString(), "payee", payee, "amountCents", amountCents))
                .post("/payouts").then();
    }

    private static void faults(List<String> unreachablePayees) {
        given().contentType(ContentType.JSON)
                .body(Map.of("declinedPlayers", List.of(), "delayMillis", 0, "unreachablePayees", unreachablePayees))
                .put("/psp/faults").then().statusCode(204);
    }
}
