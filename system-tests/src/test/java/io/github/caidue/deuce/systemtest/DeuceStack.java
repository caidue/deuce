package io.github.caidue.deuce.systemtest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.awaitility.Awaitility;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.output.Slf4jLogConsumer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.lifecycle.Startables;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/**
 * The whole saga landscape in containers, wired like infra/compose: Postgres with the same init script (one login
 * per service), Kafka, Kafka Connect with the same connector files, Redis, a Temporal dev server, and the services
 * themselves, each started from its built {@code target/quarkus-app} folder on a plain JRE image.
 */
final class DeuceStack {

    private static final Path ROOT = Path.of("..").toAbsolutePath().normalize();
    private static DeuceStack shared;

    /** One landscape for all system tests of the build: started on first use, stopped when the JVM exits. */
    static synchronized DeuceStack shared() {
        if (shared == null) {
            DeuceStack stack = new DeuceStack();
            stack.start();
            Runtime.getRuntime().addShutdownHook(new Thread(stack::stop));
            shared = stack;
        }
        return shared;
    }
    private static final List<String> CONNECTORS = List.of("booking-outbox", "player-outbox", "payment-outbox", "weather-outbox",
            "tournament-outbox", "coaching-outbox");

    private final Network network = Network.newNetwork();

    private final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18.7")
            .withNetwork(network).withNetworkAliases("postgres")
            .withCommand("postgres", "-c", "wal_level=logical", "-c", "max_connections=300")
            .withCopyFileToContainer(MountableFile.forHostPath(ROOT.resolve("infra/compose/postgres/init/01-databases.sql")),
                    "/docker-entrypoint-initdb.d/01-databases.sql");

    private final KafkaContainer kafka = new KafkaContainer("apache/kafka:4.4.0")
            .withNetwork(network).withListener("kafka:19092");

    private final GenericContainer<?> connect = new GenericContainer<>("quay.io/debezium/connect:3.7.1.Final")
            .withNetwork(network)
            .withEnv(Map.of("BOOTSTRAP_SERVERS", "kafka:19092", "GROUP_ID", "deuce-connect",
                    "CONFIG_STORAGE_TOPIC", "connect_configs", "OFFSET_STORAGE_TOPIC", "connect_offsets",
                    "STATUS_STORAGE_TOPIC", "connect_statuses", "CONNECT_CONFIG_STORAGE_REPLICATION_FACTOR", "1",
                    "CONNECT_OFFSET_STORAGE_REPLICATION_FACTOR", "1", "CONNECT_STATUS_STORAGE_REPLICATION_FACTOR", "1",
                    "CONNECT_EXACTLY_ONCE_SOURCE_SUPPORT", "enabled"))
            .withExposedPorts(8083)
            .waitingFor(Wait.forHttp("/").forStatusCode(200));

    /** Like compose: saga-orchestrator reaches payment-service only through Toxiproxy, so the lab can cut the link. */
    private final GenericContainer<?> toxiproxy = new GenericContainer<>("ghcr.io/shopify/toxiproxy:2.13.0")
            .withNetwork(network).withNetworkAliases("toxiproxy")
            .withCopyFileToContainer(MountableFile.forClasspathResource("toxiproxy.json"), "/config/toxiproxy.json")
            .withCommand("-host=0.0.0.0", "-config=/config/toxiproxy.json")
            .withExposedPorts(8474)
            .waitingFor(Wait.forHttp("/version").forPort(8474));

    private final GenericContainer<?> redis = new GenericContainer<>("redis:8.8.4")
            .withNetwork(network).withNetworkAliases("redis").withExposedPorts(6379);

    private final GenericContainer<?> temporal = new GenericContainer<>("temporalio/temporal:1.10.1")
            .withNetwork(network).withNetworkAliases("temporal")
            .withCommand("server", "start-dev", "--ip", "0.0.0.0", "--namespace", "deuce")
            .withExposedPorts(7233)
            .waitingFor(Wait.forListeningPort());

    /** Short holds, so a test can let one run out while the saga is still charging (5 minutes in the services). */
    static final Duration HOLD_TTL = Duration.ofSeconds(12);

    final GenericContainer<?> booking = service("booking-service", 8101, Map.of(
            "_PROD_QUARKUS_DATASOURCE_JDBC_URL", "jdbc:postgresql://postgres:5432/booking",
            "_PROD_QUARKUS_REDIS_HOSTS", "redis://redis:6379",
            "DEUCE_BOOKING_HOLD_TTL", HOLD_TTL.toString(),
            "DEUCE_BOOKING_HORROR_STORY_WAIT", "PT10S",
            "DEUCE_BOOKING_WAITLIST_WAIT", "PT5S",
            "QUARKUS_REST_CLIENT_SAGA_ORCHESTRATOR_URL", "http://saga-orchestrator:8104",
            "QUARKUS_REST_CLIENT_PLAYER_SERVICE_URL", "http://player-service:8102"));
    final GenericContainer<?> player = service("player-service", 8102, Map.of(
            "_PROD_QUARKUS_DATASOURCE_JDBC_URL", "jdbc:postgresql://postgres:5432/player",
            "QUARKUS_REST_CLIENT_PAYMENT_SERVICE_URL", "http://payment-service:8103"));
    final GenericContainer<?> payment = service("payment-service", 8103, Map.of(
            "_PROD_QUARKUS_DATASOURCE_JDBC_URL", "jdbc:postgresql://postgres:5432/payment",
            "QUARKUS_REST_CLIENT_BOOKING_SERVICE_URL", "http://booking-service:8101"));
    final GenericContainer<?> orchestrator = service("saga-orchestrator", 8104, Map.of(
            "_PROD_QUARKUS_TEMPORAL_CONNECTION_TARGET", "temporal:7233",
            "QUARKUS_REST_CLIENT_BOOKING_SERVICE_URL", "http://booking-service:8101",
            "QUARKUS_REST_CLIENT_PLAYER_SERVICE_URL", "http://player-service:8102",
            "QUARKUS_REST_CLIENT_PAYMENT_SERVICE_URL", "http://toxiproxy:18103"));
    final GenericContainer<?> weather = service("weather-service", 8106, Map.of(
            "_PROD_QUARKUS_DATASOURCE_JDBC_URL", "jdbc:postgresql://postgres:5432/weather"));
    final GenericContainer<?> tournament = service("tournament-service", 8108, Map.of(
            "_PROD_QUARKUS_DATASOURCE_JDBC_URL", "jdbc:postgresql://postgres:5432/tournament",
            "_PROD_QUARKUS_REDIS_HOSTS", "redis://redis:6379",
            "QUARKUS_REST_CLIENT_PLAYER_SERVICE_URL", "http://player-service:8102"));
    final GenericContainer<?> coaching = service("coaching-service", 8109, Map.of(
            "_PROD_QUARKUS_DATASOURCE_JDBC_URL", "jdbc:postgresql://postgres:5432/coaching",
            "_PROD_QUARKUS_TEMPORAL_CONNECTION_TARGET", "temporal:7233",
            "QUARKUS_REST_CLIENT_BOOKING_SERVICE_URL", "http://booking-service:8101",
            "QUARKUS_REST_CLIENT_PAYMENT_SERVICE_URL", "http://payment-service:8103"));
    final GenericContainer<?> lab = service("lab-service", 8107, Map.of(
            "_PROD_QUARKUS_DATASOURCE_JDBC_URL", "jdbc:postgresql://postgres:5432/lab",
            "QUARKUS_REST_CLIENT_BOOKING_SERVICE_URL", "http://booking-service:8101",
            "QUARKUS_REST_CLIENT_PLAYER_SERVICE_URL", "http://player-service:8102",
            "QUARKUS_REST_CLIENT_PAYMENT_SERVICE_URL", "http://payment-service:8103",
            "QUARKUS_REST_CLIENT_WEATHER_SERVICE_URL", "http://weather-service:8106",
            "QUARKUS_REST_CLIENT_TOURNAMENT_SERVICE_URL", "http://tournament-service:8108",
            "QUARKUS_REST_CLIENT_COACHING_SERVICE_URL", "http://coaching-service:8109",
            "DEUCE_LAB_GATEWAY_URL", "http://gateway:8080",
            "DEUCE_LAB_TOXIPROXY_HOST", "toxiproxy"));

    /** The entry point for clients (ADR 0014): routes to the services, limits booking attempts per player in Redis. */
    final GenericContainer<?> gateway = service("gateway", 8080, Map.of(
            "DEUCE_GATEWAY_BACKENDS_BOOKING_URL", "http://booking-service:8101",
            "DEUCE_GATEWAY_BACKENDS_PLAYER_URL", "http://player-service:8102",
            "DEUCE_GATEWAY_BACKENDS_NOTIFICATION_URL", "http://notification-service:8105",
            "DEUCE_GATEWAY_BACKENDS_WEATHER_URL", "http://weather-service:8106",
            "DEUCE_GATEWAY_BACKENDS_LAB_URL", "http://lab-service:8107",
            "DEUCE_GATEWAY_BACKENDS_TOURNAMENT_URL", "http://tournament-service:8108",
            "DEUCE_GATEWAY_BACKENDS_COACHING_URL", "http://coaching-service:8109",
            "DEUCE_GATEWAY_RATE_LIMIT_REDIS_URL", "redis://redis:6379"));

    private GenericContainer<?> service(String name, int port, Map<String, String> env) {
        Path app = ROOT.resolve("services").resolve(name).resolve("target/quarkus-app");
        if (!Files.exists(app.resolve("quarkus-run.jar"))) {
            throw new IllegalStateException(app + " is missing: build the services first (./mvnw package)");
        }
        Map<String, String> all = new HashMap<>(env);
        all.put("_PROD_KAFKA_BOOTSTRAP_SERVERS", "kafka:19092");
        all.put("QUARKUS_OTEL_SDK_DISABLED", "true");
        return new GenericContainer<>("eclipse-temurin:25-jre")
                .withNetwork(network).withNetworkAliases(name)
                .withCopyFileToContainer(MountableFile.forHostPath(app), "/app")
                .withCommand("java", "-Xmx256m", "-jar", "/app/quarkus-run.jar")
                .withEnv(all)
                .withExposedPorts(port)
                .withLogConsumer(new Slf4jLogConsumer(org.slf4j.LoggerFactory.getLogger(name)))
                .waitingFor(Wait.forHttp("/q/health/ready").forPort(port).forStatusCode(200)
                        .withStartupTimeout(Duration.ofMinutes(2)));
    }

    void start() {
        Startables.deepStart(postgres, kafka, redis, temporal, toxiproxy).join();
        createTelemetryTopic();
        Startables.deepStart(connect, booking, player, payment, orchestrator, weather, tournament, coaching, lab, gateway).join();
        // The services have created their outbox tables and publications; now Debezium can stream them.
        CONNECTORS.forEach(this::registerConnector);
    }

    void stop() {
        List.of(gateway, lab, coaching, tournament, weather, orchestrator, payment, player, booking, connect, toxiproxy, temporal, redis, kafka, postgres)
                .forEach(GenericContainer::stop);
        network.close();
    }

    String url(GenericContainer<?> service) {
        return "http://%s:%d".formatted(service.getHost(), service.getFirstMappedPort());
    }

    /** Every committed record of a topic so far, one value per line (read with the console consumer in the container). */
    String topic(String topic) {
        try {
            var result = kafka.execInContainer("/opt/kafka/bin/kafka-console-consumer.sh", "--bootstrap-server",
                    "kafka:19092", "--topic", topic, "--from-beginning", "--timeout-ms", "5000",
                    "--isolation-level", "read_committed");
            return result.getStdout();
        } catch (Exception e) {
            throw new IllegalStateException("Could not read " + topic, e);
        }
    }

    /** Like kafka-init in compose: the topics no connector owns (telemetry, ADR 0011; commands, ADR 0012). */
    private void createTelemetryTopic() {
        for (String topic : List.of("lab.saga-steps", "player.commands", "payment.commands", "booking.commands")) {
            try {
                var result = kafka.execInContainer("/opt/kafka/bin/kafka-topics.sh", "--bootstrap-server", "kafka:19092",
                        "--create", "--if-not-exists", "--topic", topic, "--partitions", "3", "--replication-factor", "1");
                if (result.getExitCode() != 0) {
                    throw new IllegalStateException(result.getStderr());
                }
            } catch (Exception e) {
                throw new IllegalStateException("Could not create " + topic, e);
            }
        }
    }

    private void registerConnector(String name) {
        HttpClient http = HttpClient.newHttpClient();
        String base = "http://%s:%d/connectors/%s".formatted(connect.getHost(), connect.getMappedPort(8083), name);
        try {
            HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(base + "/config"))
                    .header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofFile(ROOT.resolve("infra/compose/debezium/" + name + ".json")))
                    .build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                throw new IllegalStateException("Could not register " + name + ": " + response.body());
            }
            Awaitility.await().atMost(Duration.ofMinutes(1)).until(() -> http.send(
                    HttpRequest.newBuilder(URI.create(base + "/status")).build(), HttpResponse.BodyHandlers.ofString())
                    .body().contains("\"tasks\":[{\"id\":0,\"state\":\"RUNNING\""));
        } catch (Exception e) {
            throw new IllegalStateException("Could not register " + name, e);
        }
    }
}
