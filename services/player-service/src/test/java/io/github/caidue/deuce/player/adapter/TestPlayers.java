package io.github.caidue.deuce.player.adapter;

import static io.restassured.RestAssured.given;

import io.restassured.http.ContentType;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

/** Fresh players per test, so tests never share quota. */
final class TestPlayers {

    private TestPlayers() {}

    static String register(String membership) {
        String id = membership.toLowerCase() + "-" + UUID.randomUUID();
        given().contentType(ContentType.JSON).body(Map.of("name", id, "membership", membership))
                .put("/players/" + id).then().statusCode(204);
        return id;
    }

    static List<String> members(int count) {
        return IntStream.range(0, count).mapToObj(i -> register("MEMBER")).toList();
    }
}
