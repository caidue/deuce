package io.github.caidue.deuce.player.adapter;

import static io.restassured.RestAssured.given;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class QuotaApiTest {

    static ValidatableResponse reserve(UUID booking, List<String> players) {
        return reserve(booking, players, Instant.now().plus(Duration.ofDays(1)));
    }

    static ValidatableResponse reserve(UUID booking, List<String> players, Instant slotEndsAt) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("bookingId", booking.toString(), "playerIds", players, "sagaType", "epic",
                        "slotEndsAt", slotEndsAt.toString()))
                .post("/quota-reservations").then();
    }

    @Test
    void reservesOnceForAllPlayersAndReleases() {
        List<String> players = TestPlayers.members(4);
        UUID booking = UUID.randomUUID();

        reserve(booking, players).statusCode(200).body("playerIds", contains(players.toArray()));
        reserve(booking, players).statusCode(200);   // retried by the orchestrator: same result, no second claim
        given().get("/quota-reservations/" + booking).then().statusCode(200);
        given().get("/players").then().body("find { it.id == '%s' }.openBookings".formatted(players.getFirst()), equalTo(1));

        given().delete("/quota-reservations/" + booking).then().statusCode(204);
        given().delete("/quota-reservations/" + booking).then().statusCode(204);
        given().get("/quota-reservations/" + booking).then().statusCode(404);
        given().get("/players").then().body("find { it.id == '%s' }.openBookings".formatted(players.getFirst()), equalTo(0));
        try (SagaStepsProbe steps = new SagaStepsProbe()) {
            steps.awaitExactly(booking, "RESERVE_QUOTA", "RELEASE_QUOTA");
        }
    }

    @Test
    void rejectsAllOrNothing() {
        String member = TestPlayers.register("MEMBER");
        String guest = TestPlayers.register("GUEST");
        reserve(UUID.randomUUID(), List.of(guest)).statusCode(200);

        UUID booking = UUID.randomUUID();
        reserve(booking, List.of(member, guest)).statusCode(409)
                .contentType("application/problem+json")
                .body("type", equalTo("QUOTA_EXCEEDED"))
                .body("detail", org.hamcrest.Matchers.containsString(guest));
        given().get("/quota-reservations/" + booking).then().statusCode(404);
        given().get("/players").then().body("find { it.id == '%s' }.openBookings".formatted(member), equalTo(0));
        try (SagaStepsProbe steps = new SagaStepsProbe()) {
            steps.awaitExactly(booking, "RESERVE_QUOTA:REJECTED");
        }
    }

    @Test
    void membersHaveThreeOpenBookings() {
        String member = TestPlayers.register("MEMBER");
        for (int i = 0; i < 3; i++) {
            reserve(UUID.randomUUID(), List.of(member)).statusCode(200);
        }
        reserve(UUID.randomUUID(), List.of(member)).statusCode(409).body("type", equalTo("QUOTA_EXCEEDED"));
    }

    @Test
    void aPlayedBookingFreesTheQuota() {
        String guest = TestPlayers.register("GUEST");
        reserve(UUID.randomUUID(), List.of(guest), Instant.now().plusSeconds(2)).statusCode(200);
        reserve(UUID.randomUUID(), List.of(guest)).statusCode(409).body("type", equalTo("QUOTA_EXCEEDED"));

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                given().get("/players").then().body("find { it.id == '%s' }.openBookings".formatted(guest), equalTo(0)));
        reserve(UUID.randomUUID(), List.of(guest)).statusCode(200);
    }

    @Test
    void rejectsPlayersWithoutMembershipOrUnknown() {
        List<String> players = new ArrayList<>(TestPlayers.members(3));
        players.add(TestPlayers.register("NONE"));
        reserve(UUID.randomUUID(), players).statusCode(409).body("type", equalTo("NO_MEMBERSHIP"));
        reserve(UUID.randomUUID(), List.of("nobody-" + UUID.randomUUID())).statusCode(409)
                .body("type", equalTo("UNKNOWN_PLAYER"));
    }

    @Test
    void listsSeededPlayers() {
        given().get("/players").then().statusCode(200).body("id", hasItem("ana"));
    }
}
