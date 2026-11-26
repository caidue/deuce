package io.github.caidue.deuce.gateway;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Routing by path prefix and the per-player limit on booking attempts (ADR 0014). */
@QuarkusTest
@QuarkusTestResource(EchoBackendAndRedis.class)
class GatewayTest {

    @Test
    void forwardsEachPathPrefixWithBodyAndHeaders() {
        given().get("/courts/clay-1/availability?date=2030-06-05").then().statusCode(200)
                .body("method", equalTo("GET")).body("path", equalTo("/courts/clay-1/availability?date=2030-06-05"));
        given().header("X-Player-Id", "ana").contentType(ContentType.JSON).body("{\"courtId\":\"clay-1\"}")
                .post("/doubles-bookings").then().statusCode(202)
                .body("player", equalTo("ana")).body("body", equalTo("{\"courtId\":\"clay-1\"}"));
        given().get("/lab/runs").then().statusCode(200).body("path", equalTo("/lab/runs"));
        given().get("/tournaments").then().statusCode(200).body("path", equalTo("/tournaments"));
        given().get("/coaches").then().statusCode(200).body("path", equalTo("/coaches"));
    }

    @Test
    void doesNotExposeInternalApis() {
        given().get("/charges?bookingId=" + UUID.randomUUID()).then().statusCode(404);
        given().get("/quota-reservations/" + UUID.randomUUID()).then().statusCode(404);
    }

    @Test
    void turnsAPlayerBackAfterTooManyBookingAttempts() {
        String player = "rush-" + UUID.randomUUID();

        List<Integer> statuses = new ArrayList<>();
        Response refused = null;
        for (int attempt = 0; attempt < 5; attempt++) {
            Response response = attempt(player);
            statuses.add(response.statusCode());
            if (response.statusCode() == 429) {
                refused = response;
            }
        }

        assertThat(statuses).containsExactly(202, 202, 202, 429, 429);
        assertThat(refused.contentType()).isEqualTo("application/problem+json");
        assertThat(refused.jsonPath().getString("type")).isEqualTo("RATE_LIMITED");
        assertThat(Long.parseLong(refused.header("Retry-After"))).isBetween(1L, 60L);
        assertThat(attempt("someone-else-" + UUID.randomUUID()).statusCode()).as("other players").isEqualTo(202);
    }

    @Test
    void limitsOnlyBookingAttempts() {
        String player = "reader-" + UUID.randomUUID();
        for (int i = 0; i < 6; i++) {
            given().header("X-Player-Id", player).get("/doubles-bookings/" + UUID.randomUUID()).then().statusCode(200);
            given().header("X-Player-Id", player).post("/bookings/" + UUID.randomUUID() + "/confirmation").then()
                    .statusCode(202);
        }
    }

    private static Response attempt(String player) {
        return given().header("X-Player-Id", player).contentType(ContentType.JSON).body("{}").post("/bookings");
    }
}
