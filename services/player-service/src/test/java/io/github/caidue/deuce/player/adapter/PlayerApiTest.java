package io.github.caidue.deuce.player.adapter;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Players and their rating (ADR 0017): tournaments read one player at a time. */
@QuarkusTest
class PlayerApiTest {

    @Test
    void aNewPlayerStartsAt1000AndAnUpdateWithoutARatingKeepsIt() {
        String id = "rated-" + UUID.randomUUID();
        register(id, Map.of("name", "Ana", "membership", "MEMBER"));
        given().get("/players/" + id).then().statusCode(200)
                .body("name", equalTo("Ana")).body("membership", equalTo("MEMBER")).body("rating", equalTo(1000))
                .body("maxOpenBookings", equalTo(3)).body("openBookings", equalTo(0));

        register(id, Map.of("name", "Ana", "membership", "MEMBER", "rating", 1840));
        register(id, Map.of("name", "Ana B.", "membership", "GUEST"));

        given().get("/players/" + id).then().statusCode(200)
                .body("name", equalTo("Ana B.")).body("rating", equalTo(1840)).body("maxOpenBookings", equalTo(1));
        given().get("/players").then().body("find { it.id == '%s' }.rating".formatted(id), equalTo(1840));
    }

    @Test
    void anUnknownPlayerIsNotFound() {
        given().get("/players/nobody-" + UUID.randomUUID()).then().statusCode(404)
                .contentType("application/problem+json").body("type", equalTo("PLAYER_NOT_FOUND"));
    }

    @Test
    void aRatingOutsideTheScaleIsRefused() {
        given().contentType(ContentType.JSON).body(Map.of("name", "X", "membership", "MEMBER", "rating", 3001))
                .put("/players/out-of-scale").then().statusCode(400);
    }

    private static void register(String id, Map<String, Object> body) {
        given().contentType(ContentType.JSON).body(body).put("/players/" + id).then().statusCode(204);
    }
}
