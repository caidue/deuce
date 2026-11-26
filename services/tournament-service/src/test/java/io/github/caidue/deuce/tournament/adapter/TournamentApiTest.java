package io.github.caidue.deuce.tournament.adapter;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;

import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import io.quarkus.redis.datasource.RedisDataSource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;

/** Entry lists through the API (ADR 0017), against real Postgres and Redis (Dev Services). */
@QuarkusTest
@TestProfile(TournamentApiTest.KeepOutboxRows.class)
class TournamentApiTest {

    public static class KeepOutboxRows implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("quarkus.debezium-outbox.remove-after-insert", "false");
        }
    }

    @Inject
    FakePlayers players;

    @Inject
    DataSource dataSource;

    @Inject
    RedisDataSource redis;

    @Test
    void aStrongLateEntrantTakesTheWeakestPlaceAndAWithdrawalMovesTheWaitlistUp() throws Exception {
        String cup = announce(2);
        String ana = member(1500);
        String ben = member(1200);
        String carla = member(1100);
        String eva = member(1300);

        enter(cup, ana).statusCode(200).body("status", equalTo("IN_DRAW")).body("position", equalTo(1));
        enter(cup, ben).statusCode(200).body("status", equalTo("IN_DRAW")).body("position", equalTo(2));
        enter(cup, carla).statusCode(200).body("status", equalTo("WAITLISTED")).body("position", equalTo(1));
        enter(cup, eva).statusCode(200).body("status", equalTo("IN_DRAW")).body("position", equalTo(2))
                .body("rating", equalTo(1300));

        given().get("/tournaments/" + cup).then().statusCode(200)
                .body("tournament.entries", equalTo(4))
                .body("draw.playerId", contains(ana, eva))
                .body("waitlist.playerId", contains(ben, carla))
                .body("waitlist.position", contains(1, 2));
        given().get("/tournaments/" + cup + "/entries/" + ben).then().statusCode(200)
                .body("status", equalTo("WAITLISTED")).body("position", equalTo(1));

        given().post("/tournaments/" + cup + "/entries/" + ana + "/withdrawal").then().statusCode(200)
                .body("status", equalTo("WITHDRAWN")).body("position", nullValue());

        given().get("/tournaments/" + cup).then()
                .body("draw.playerId", contains(eva, ben)).body("waitlist.playerId", contains(carla));
        given().get("/tournaments/" + cup + "/entries/" + ana).then().statusCode(200).body("status", equalTo("WITHDRAWN"));

        assertThat(events(cup)).containsExactly(
                ana + " IN_DRAW 1 ENTERED",
                ben + " IN_DRAW 2 ENTERED",
                carla + " WAITLISTED 1 ENTERED",
                eva + " IN_DRAW 2 ENTERED",
                ben + " WAITLISTED 1 MOVED_TO_WAITLIST",
                ana + " WITHDRAWN - WITHDRAWN",
                ben + " IN_DRAW 2 MOVED_INTO_DRAW");
    }

    @Test
    void theDatabaseAnswersWhenRedisHasLostTheList() {
        String cup = announce(2);
        String ana = member(1400);
        String ben = member(1200);
        String carla = member(1000);
        enter(cup, ana).statusCode(200);
        enter(cup, ben).statusCode(200);
        enter(cup, carla).statusCode(200);

        redis.key(String.class).del("tournament:" + cup, "tournament:" + cup + ":entries");

        given().get("/tournaments/" + cup).then().statusCode(200)
                .body("draw.playerId", contains(ana, ben)).body("waitlist.playerId", contains(carla));
        given().get("/tournaments/" + cup + "/entries/" + carla).then()
                .body("status", equalTo("WAITLISTED")).body("position", equalTo(1));

        // The next change writes the whole list again.
        enter(cup, member(1100)).statusCode(200).body("status", equalTo("WAITLISTED")).body("position", equalTo(1));
        assertThat(redis.sortedSet(String.class).zcard("tournament:" + cup + ":entries")).isEqualTo(4);
    }

    @Test
    void entriesAtTheSameMomentAreDecidedOneAfterTheOther() throws Exception {
        String cup = announce(4);
        List<String> entrants = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            entrants.add(member(1000 + i * 10));
        }
        List<Callable<Integer>> attempts = entrants.stream()
                .<Callable<Integer>>map(player -> () -> enter(cup, player).extract().statusCode()).toList();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Future<Integer> status : pool.invokeAll(attempts)) {
                assertThat(status.get()).isEqualTo(200);
            }
        }

        given().get("/tournaments/" + cup).then()
                .body("draw.playerId", contains(entrants.get(11), entrants.get(10), entrants.get(9), entrants.get(8)))
                .body("waitlist.size()", equalTo(8));
        // Twelve entries, twelve distinct places in the entry order: the tournament lock let one decide at a time.
        try (Connection connection = dataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(
                        "SELECT count(DISTINCT sequence) FROM entry WHERE tournament_id = ?::uuid")) {
            select.setString(1, cup);
            try (ResultSet rows = select.executeQuery()) {
                rows.next();
                assertThat(rows.getInt(1)).isEqualTo(12);
            }
        }
    }

    @Test
    void refusalsCarryTheirProblemType() {
        String cup = announce(2);
        String ana = member(1500);
        String guest = "guest-" + UUID.randomUUID();
        players.guest(guest, 2000);
        enter(cup, ana).statusCode(200);

        enter(cup, ana).statusCode(409).contentType("application/problem+json").body("type", equalTo("ALREADY_ENTERED"));
        enter(cup, guest).statusCode(403).body("type", equalTo("NOT_A_MEMBER"));
        enter(cup, "nobody-" + UUID.randomUUID()).statusCode(404).body("type", equalTo("PLAYER_NOT_FOUND"));
        enter(UUID.randomUUID().toString(), ana).statusCode(404).body("type", equalTo("TOURNAMENT_NOT_FOUND"));
        given().get("/tournaments/" + UUID.randomUUID()).then().statusCode(404).body("type", equalTo("TOURNAMENT_NOT_FOUND"));
        given().get("/tournaments/" + cup + "/entries/" + guest).then().statusCode(404).body("type", equalTo("NOT_ENTERED"));
        given().post("/tournaments/" + cup + "/entries/" + guest + "/withdrawal").then().statusCode(404)
                .body("type", equalTo("NOT_ENTERED"));
        given().contentType(ContentType.JSON).body(Map.of("name", "Cup", "startsAt", "2030-01-02T10:00:00Z",
                        "drawSize", 8, "entriesCloseAt", "2030-01-03T10:00:00Z"))
                .post("/tournaments").then().statusCode(400).body("type", equalTo("INVALID_TOURNAMENT"));
    }

    @Test
    void listsTheTournaments() {
        String cup = announce(8);
        given().get("/tournaments").then().statusCode(200).body("id", hasItem(cup));
    }

    private static String announce(int drawSize) {
        Instant close = Instant.now().plus(Duration.ofDays(5));
        return given().contentType(ContentType.JSON)
                .body(Map.of("name", "Cup " + UUID.randomUUID(), "startsAt", close.plus(Duration.ofDays(2)).toString(),
                        "drawSize", drawSize, "entriesCloseAt", close.toString()))
                .post("/tournaments").then().statusCode(200).body("entries", equalTo(0)).extract().path("id");
    }

    private String member(int rating) {
        String id = "member-" + UUID.randomUUID();
        players.member(id, rating);
        return id;
    }

    private static ValidatableResponse enter(String tournament, String player) {
        return given().contentType(ContentType.JSON).body(Map.of("playerId", player))
                .post("/tournaments/" + tournament + "/entries").then();
    }

    /** The outbox rows of the tournament in order, each checked against its contract. */
    private List<String> events(String tournament) throws Exception {
        Schema schema;
        try (InputStream in = Files.newInputStream(Path.of("../../contracts/events/tournament/tournament-entry-changed.v1.json"))) {
            schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_7).getSchema(in, InputFormat.JSON);
        }
        List<String> events = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
                PreparedStatement select = connection.prepareStatement("""
                        SELECT aggregatetype, type, payload::jsonb ->> 'playerId' AS player, payload::jsonb ->> 'status' AS status,
                               coalesce(payload::jsonb ->> 'position', '-') AS position, payload::jsonb ->> 'reason' AS reason,
                               payload
                        FROM outbox_event WHERE aggregateid = ? ORDER BY timestamp, ctid
                        """)) {
            select.setString(1, tournament);
            try (ResultSet rows = select.executeQuery()) {
                while (rows.next()) {
                    assertThat(rows.getString("aggregatetype")).isEqualTo("tournament");
                    assertThat(rows.getString("type")).isEqualTo("TournamentEntryChanged.v1");
                    assertThat(schema.validate(rows.getString("payload"), InputFormat.JSON)).isEmpty();
                    events.add(String.join(" ", rows.getString("player"), rows.getString("status"),
                            rows.getString("position"), rows.getString("reason")));
                }
            }
        }
        return events;
    }
}
