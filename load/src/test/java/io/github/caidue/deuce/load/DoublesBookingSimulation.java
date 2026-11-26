package io.github.caidue.deuce.load;

import static io.gatling.javaapi.core.CoreDsl.StringBody;
import static io.gatling.javaapi.core.CoreDsl.constantUsersPerSec;
import static io.gatling.javaapi.core.CoreDsl.global;
import static io.gatling.javaapi.core.CoreDsl.group;
import static io.gatling.javaapi.core.CoreDsl.jsonPath;
import static io.gatling.javaapi.core.CoreDsl.scenario;
import static io.gatling.javaapi.http.HttpDsl.http;
import static io.gatling.javaapi.http.HttpDsl.status;

import io.gatling.javaapi.core.ChainBuilder;
import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Simulation;
import io.gatling.javaapi.http.HttpProtocolBuilder;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

/**
 * Books doubles at a steady rate with one saga variant (system property {@code saga}) and measures each booking end to
 * end: the request, then polling until the saga ended, as one Gatling group. Every booking gets four fresh members and a
 * slot of its own, so the only contention is the services' own; all payments go through.
 *
 * <p>Properties: saga (epic … anthology), rate (bookings per second, default 2), seconds (default 30),
 * booking (default http://localhost:8101), player (http://localhost:8102), payment (http://localhost:8103).
 */
public class DoublesBookingSimulation extends Simulation {

    private static final String SAGA = System.getProperty("saga", "epic");
    private static final double RATE = Double.parseDouble(System.getProperty("rate", "2"));
    private static final int SECONDS = Integer.getInteger("seconds", 30);
    private static final String BOOKING = System.getProperty("booking", "http://localhost:8101");
    private static final String PLAYER = System.getProperty("player", "http://localhost:8102");
    private static final String PAYMENT = System.getProperty("payment", "http://localhost:8103");
    private static final ZoneId CLUB = ZoneId.of("Europe/Berlin");
    private static final List<String> COURTS = List.of("clay-1", "clay-2", "indoor-1", "padel-1");
    /**
     * A random first day per run (up to ~5000 years ahead, still four-digit years), so slots booked by earlier runs do
     * not collide. Deriving it from the clock let two runs in the same minute fight over the same slots.
     */
    private static final long FIRST_DAY = 1_000 + java.util.concurrent.ThreadLocalRandom.current().nextLong(1_800_000);
    private static final AtomicLong NEXT = new AtomicLong();

    /** One booking: four new player ids, a court and an hour no other booking of this run uses. */
    private static final Iterator<Map<String, Object>> BOOKINGS = Stream.generate(() -> {
        long n = NEXT.getAndIncrement();
        String run = UUID.randomUUID().toString().substring(0, 8);
        String startsAt = LocalDate.now(CLUB).plusDays(FIRST_DAY + n / 44)
                .atTime(LocalTime.of(9 + (int) (n / 4 % 11), 0)).atZone(CLUB).toInstant().toString();
        return Map.<String, Object>of("court", COURTS.get((int) (n % 4)), "startsAt", startsAt,
                "p1", "load-" + run + "-ana", "p2", "load-" + run + "-ben", "p3", "load-" + run + "-carla",
                "p4", "load-" + run + "-dan");
    }).iterator();

    private static ChainBuilder register(String player) {
        return http("register player").put(PLAYER + "/players/#{" + player + "}")
                .body(StringBody("{\"name\":\"#{" + player + "}\",\"membership\":\"MEMBER\"}")).asJson()
                .check(status().is(204)).toChainBuilder();
    }

    private final ScenarioBuilder book = scenario("book doubles (" + SAGA + ")")
            .feed(BOOKINGS)
            .exec(register("p1"), register("p2"), register("p3"), register("p4"))
            .exec(session -> session.set("started", System.nanoTime()))
            .group("saga end to end").on(
                    http("book").post(BOOKING + "/doubles-bookings").header("X-Saga-Type", SAGA)
                            .body(StringBody("{\"courtId\":\"#{court}\",\"startsAt\":\"#{startsAt}\","
                                    + "\"playerIds\":[\"#{p1}\",\"#{p2}\",\"#{p3}\",\"#{p4}\"]}")).asJson()
                            .check(status().in(201, 202, 409, 504), jsonPath("$.bookingId").saveAs("booking"),
                                    jsonPath("$.status").saveAs("status")),
                    group("until final").on(
                            io.gatling.javaapi.core.CoreDsl.asLongAs(s -> "PENDING".equals(s.getString("status"))).on(
                                    io.gatling.javaapi.core.CoreDsl.pause(Duration.ofMillis(100)),
                                    http("poll").get(BOOKING + "/doubles-bookings/#{booking}")
                                            .check(jsonPath("$.status").saveAs("status")))))
            .exec(session -> {
                RESULTS.add(new Result((System.nanoTime() - session.getLong("started")) / 1_000_000,
                        session.getString("status")));
                return session;
            })
            .exec(http("confirmed").get(BOOKING + "/doubles-bookings/#{booking}")
                    .check(jsonPath("$.status").is("CONFIRMED")));

    private record Result(long millis, String status) {}

    private static final java.util.Queue<Result> RESULTS = new java.util.concurrent.ConcurrentLinkedQueue<>();

    private final HttpProtocolBuilder protocol = http.acceptHeader("application/json").shareConnections();

    {
        setUp(book.injectOpen(constantUsersPerSec(RATE).during(Duration.ofSeconds(SECONDS))))
                .protocols(protocol)
                .maxDuration(Duration.ofSeconds(SECONDS + 120L))
                .assertions(global().failedRequests().percent().lt(100.0));
    }

    /** target/load-&lt;saga&gt;.json: end-to-end percentiles and outcomes, for the README table. */
    @Override
    public void after() {
        List<Long> times = RESULTS.stream().map(Result::millis).sorted().toList();
        long confirmed = RESULTS.stream().filter(r -> "CONFIRMED".equals(r.status())).count();
        String json = "{\"saga\":\"%s\",\"rate\":%s,\"seconds\":%d,\"bookings\":%d,\"confirmed\":%d,\"failed\":%d,"
                .formatted(SAGA, RATE, SECONDS, times.size(), confirmed, times.size() - confirmed)
                + "\"p50\":%d,\"p95\":%d,\"p99\":%d,\"max\":%d}".formatted(pct(times, 50), pct(times, 95),
                pct(times, 99), times.isEmpty() ? 0 : times.getLast());
        try {
            java.nio.file.Path folder = java.nio.file.Path.of("target", "load-results").toAbsolutePath();
            java.nio.file.Files.createDirectories(folder);
            java.nio.file.Files.writeString(folder.resolve(SAGA + ".json"), json);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        System.out.println("LOAD RESULT " + json);
    }

    private static long pct(List<Long> sorted, int percentile) {
        return sorted.isEmpty() ? 0 : sorted.get(Math.min(sorted.size() - 1, sorted.size() * percentile / 100));
    }

    @Override
    public void before() {
        // A clean provider: no declined players, no delay (the lab may have left faults behind).
        try {
            HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(PAYMENT + "/psp/faults"))
                    .header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString("{\"declinedPlayers\":[],\"delayMillis\":0}")).build(),
                    HttpResponse.BodyHandlers.discarding());
        } catch (Exception e) {
            throw new IllegalStateException("payment-service is not reachable at " + PAYMENT, e);
        }
    }
}
