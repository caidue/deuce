package io.github.caidue.deuce.load;

import static io.gatling.javaapi.core.CoreDsl.StringBody;
import static io.gatling.javaapi.core.CoreDsl.atOnceUsers;
import static io.gatling.javaapi.core.CoreDsl.asLongAs;
import static io.gatling.javaapi.core.CoreDsl.exec;
import static io.gatling.javaapi.core.CoreDsl.jsonPath;
import static io.gatling.javaapi.core.CoreDsl.pause;
import static io.gatling.javaapi.core.CoreDsl.scenario;
import static io.gatling.javaapi.http.HttpDsl.http;
import static io.gatling.javaapi.http.HttpDsl.status;

import io.gatling.javaapi.core.ChainBuilder;
import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Simulation;
import io.gatling.javaapi.http.HttpProtocolBuilder;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Rush hour (ADR 0014): Sunday 10:00, {@code groups} groups of four (default 50, so 200 players) want one of the four
 * courts, all at once, through the gateway. Each group tries the courts one after the other, twice round, until one
 * hold works; impatient groups that keep clicking run into the gateway's limit (429). Measures how long the club takes
 * to answer everyone, who won, and whether every winner's saga confirmed.
 *
 * <p>Properties: saga (default epic), groups (default 50), gateway (http://localhost:8080), player
 * (http://localhost:8102). Run: {@code ./mvnw -pl load gatling:test -Dsimulation=RushHourSimulation -Dsaga=anthology}.
 */
public class RushHourSimulation extends Simulation {

    private static final String SAGA = System.getProperty("saga", "epic");
    private static final int GROUPS = Integer.getInteger("groups", 50);
    private static final String GATEWAY = System.getProperty("gateway", "http://localhost:8080");
    private static final String PLAYER = System.getProperty("player", "http://localhost:8102");
    private static final List<String> COURTS = List.of("clay-1", "clay-2", "indoor-1", "padel-1");
    private static final int ATTEMPTS = 2 * COURTS.size();
    private static final ZoneId CLUB = ZoneId.of("Europe/Berlin");
    /** A random Sunday far ahead, so runs do not fight over each other's slots. */
    private static final String SUNDAY_TEN = LocalDate.now(CLUB)
            .plusWeeks(1_000 + ThreadLocalRandom.current().nextLong(200_000))
            .with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).atTime(LocalTime.of(10, 0)).atZone(CLUB)
            .toInstant().toString();

    private static final Queue<Integer> STATUSES = new ConcurrentLinkedQueue<>();
    /** Final status of every group's winning booking. */
    private static final Queue<String> OUTCOMES = new ConcurrentLinkedQueue<>();
    /** Attempts that started a saga (answered with a booking id), won or not. */
    private static final java.util.concurrent.atomic.AtomicInteger SAGAS = new java.util.concurrent.atomic.AtomicInteger();
    private static volatile long firstRequest;
    private static volatile long lastAnswer;

    private static ChainBuilder register(String player) {
        return http("register player").put(PLAYER + "/players/#{" + player + "}")
                .body(StringBody("{\"name\":\"#{" + player + "}\",\"membership\":\"MEMBER\"}")).asJson()
                .check(status().is(204)).toChainBuilder();
    }

    private final ScenarioBuilder rush = scenario("rush hour (" + SAGA + ")")
            .exec(session -> {
                String group = UUID.randomUUID().toString().substring(0, 8);
                return session.setAll(Map.of("p1", "rush-" + group + "-ana", "p2", "rush-" + group + "-ben",
                        "p3", "rush-" + group + "-carla", "p4", "rush-" + group + "-dan",
                        "first", ThreadLocalRandom.current().nextInt(COURTS.size())));
            })
            .exec(register("p1"), register("p2"), register("p3"), register("p4"))
            .rendezVous(GROUPS)   // everyone clicks at 10:00 sharp
            .exec(session -> session.set("won", false))
            .asLongAs(session -> !session.getBoolean("won") && session.getInt("attempt") < ATTEMPTS, "attempt").on(
                    exec(session -> {
                        firstRequest = firstRequest == 0 ? System.nanoTime() : firstRequest;
                        return session.remove("booking").remove("answer").set("court", COURTS.get(
                                (session.getInt("first") + session.getInt("attempt")) % COURTS.size()));
                    }),
                    http("attempt").post(GATEWAY + "/doubles-bookings").header("X-Saga-Type", SAGA)
                            .header("X-Player-Id", "#{p1}")
                            .body(StringBody("{\"courtId\":\"#{court}\",\"startsAt\":\"" + SUNDAY_TEN + "\","
                                    + "\"playerIds\":[\"#{p1}\",\"#{p2}\",\"#{p3}\",\"#{p4}\"]}")).asJson()
                            .check(status().saveAs("answer"), status().in(201, 202, 409, 429, 504),
                                    jsonPath("$.bookingId").optional().saveAs("booking")),
                    exec(session -> {
                        int answer = session.contains("answer") ? session.getInt("answer") : 0;
                        STATUSES.add(answer);
                        lastAnswer = System.nanoTime();
                        if (session.contains("booking")) {
                            SAGAS.incrementAndGet();   // Epic starts a workflow even for a slot it then finds taken
                        }
                        return session.set("won", answer == 201 || answer == 202 || answer == 504);
                    }))
            .doIf(session -> session.getBoolean("won")).then(
                    exec(session -> session.set("status", "PENDING")),
                    asLongAs(session -> "PENDING".equals(session.getString("status"))).on(
                            pause(Duration.ofMillis(200)),
                            http("poll").get(GATEWAY + "/doubles-bookings/#{booking}")
                                    .check(jsonPath("$.status").saveAs("status"))),
                    exec(session -> {
                        OUTCOMES.add(session.getString("status"));
                        return session;
                    }));

    private final HttpProtocolBuilder protocol = http.acceptHeader("application/json").shareConnections();

    {
        setUp(rush.injectOpen(atOnceUsers(GROUPS))).protocols(protocol).maxDuration(Duration.ofMinutes(3));
    }

    /** target/load-results/rush-hour-&lt;saga&gt;.json, for the README. */
    @Override
    public void after() {
        long count409 = STATUSES.stream().filter(s -> s == 409).count();
        long count429 = STATUSES.stream().filter(s -> s == 429).count();
        long errors = STATUSES.stream().filter(s -> s >= 500 && s != 504 || s == 0).count();
        long confirmed = OUTCOMES.stream().filter("CONFIRMED"::equals).count();
        String json = ("{\"saga\":\"%s\",\"groups\":%d,\"attempts\":%d,\"sagasStarted\":%d,\"winnersConfirmed\":%d,"
                + "\"rejected409\":%d,\"rateLimited429\":%d,\"errors\":%d,\"everyoneAnsweredMillis\":%d}").formatted(
                SAGA, GROUPS, STATUSES.size(), SAGAS.get(), confirmed, count409, count429, errors,
                (lastAnswer - firstRequest) / 1_000_000);
        try {
            Path folder = Path.of("target", "load-results").toAbsolutePath();
            Files.createDirectories(folder);
            Files.writeString(folder.resolve("rush-hour-" + SAGA + ".json"), json);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        System.out.println("RUSH HOUR RESULT " + json);
    }
}
