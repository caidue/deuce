package io.github.caidue.deuce.booking.adapter;

import static io.github.caidue.deuce.booking.adapter.BookingApiTest.hold;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.dockerjava.api.DockerClient;
import io.github.caidue.deuce.booking.TestSlots;
import io.quarkus.test.common.WithTestResource;
import io.quarkus.test.junit.QuarkusTest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.awaitility.Awaitility;
import org.eclipse.microprofile.config.Config;
import org.eclipse.microprofile.config.ConfigProvider;
import org.jboss.logging.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.DockerClientFactory;

/**
 * Phase 1 "done when": every booking event reaches Kafka through the outbox and Debezium, also when Debezium
 * restarts or crashes. Connect runs with exactly-once source support (KIP-618): it writes the records and its
 * source offsets in one Kafka transaction, so even a crash delivers each event once to a {@code read_committed}
 * consumer. Without it, a crash redelivered the events since the last offset commit (measured 2026-11-26: the
 * two bookings around the crash arrived twice). The consumers' inbox stays, for redeliveries on their side.
 */
@QuarkusTest
@WithTestResource(OutboxRelayStack.class)
class OutboxRelayTest {

    private static final Logger LOG = Logger.getLogger(OutboxRelayTest.class);
    private static final Path CONNECTOR = Path.of("..", "..", "infra", "compose", "debezium", "booking-outbox.json");
    private static final Duration RELAY_TIMEOUT = Duration.ofSeconds(120);

    // Read in @BeforeEach, not injected: Quarkus validates injected test config in every test application.
    private String kafkaBootstrap;
    private String connectUrl;
    private String connectContainer;

    private final HttpClient http = HttpClient.newHttpClient();
    private final List<ConsumerRecord<String, String>> received = new ArrayList<>();
    private KafkaConsumer<String, String> consumer;

    @BeforeEach
    void registerConnectorAndSubscribe() throws Exception {
        Config config = ConfigProvider.getConfig();
        kafkaBootstrap = config.getValue("deuce.test.kafka", String.class);
        connectUrl = config.getValue("deuce.test.connect-url", String.class);
        connectContainer = config.getValue("deuce.test.connect-container", String.class);
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(
                        URI.create(connectUrl + "/connectors/booking-outbox/config"))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofFile(CONNECTOR))
                .build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as(response.body()).isIn(200, 201);
        Awaitility.await().atMost(RELAY_TIMEOUT).until(() -> http.send(HttpRequest.newBuilder(
                        URI.create(connectUrl + "/connectors/booking-outbox/status")).build(),
                HttpResponse.BodyHandlers.ofString()).body().contains("\"tasks\":[{\"id\":0,\"state\":\"RUNNING\""));

        consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaBootstrap,
                ConsumerConfig.GROUP_ID_CONFIG, "outbox-relay-test-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.ISOLATION_LEVEL_CONFIG, "read_committed"),
                new StringDeserializer(), new StringDeserializer());
        consumer.subscribe(List.of("booking.events"));
    }

    @AfterEach
    void closeConsumer() {
        consumer.close();
    }

    @Test
    void everyEventReachesKafkaThroughRestartsAndCrashes() {
        LocalDate day = TestSlots.freshDay();
        DockerClient docker = DockerClientFactory.instance().client();

        String beforeRestart = hold("clay-1", TestSlots.at(day, 9), "ana");
        awaitDeliveredAtLeastOnce(beforeRestart);

        // Clean restart: Connect commits its offsets on shutdown. Bookings made meanwhile wait in the WAL.
        docker.stopContainerCmd(connectContainer).withTimeout(30).exec();
        String whileStopped = hold("clay-1", TestSlots.at(day, 10), "ben");
        docker.startContainerCmd(connectContainer).exec();
        awaitDeliveredAtLeastOnce(whileStopped);
        assertThat(deliveries(beforeRestart, whileStopped)).as("exactly once after a clean restart")
                .containsEntry(beforeRestart, 1L).containsEntry(whileStopped, 1L);

        // Crash: no shutdown hook. The open transaction is aborted; committed records and offsets match.
        String beforeCrash = hold("clay-1", TestSlots.at(day, 11), "carla");
        awaitDeliveredAtLeastOnce(beforeCrash);
        docker.killContainerCmd(connectContainer).exec();
        String whileCrashed = hold("clay-1", TestSlots.at(day, 12), "dan");
        docker.startContainerCmd(connectContainer).exec();
        awaitDeliveredAtLeastOnce(whileCrashed);

        Map<String, Long> deliveries = deliveries(beforeRestart, whileStopped, beforeCrash, whileCrashed);
        LOG.infof("Deliveries per booking after a clean restart and a crash: %s", deliveries);
        assertThat(deliveries).as("exactly once, also after a crash").allSatisfy((booking, count) -> assertThat(count).isOne());
        assertThat(received).as("a redelivered event keeps its id, so the consumer's inbox can drop it")
                .allSatisfy(record -> assertThat(header(record, "id")).isNotBlank())
                .allSatisfy(record -> assertThat(header(record, "eventType")).isEqualTo("BookingHeld.v1"));
        assertThat(received.stream().collect(Collectors.groupingBy(record -> header(record, "id"),
                        Collectors.mapping(ConsumerRecord::key, Collectors.toSet()))))
                .as("one event id always belongs to the same booking")
                .allSatisfy((id, keys) -> assertThat(keys).hasSize(1));
    }

    private void awaitDeliveredAtLeastOnce(String booking) {
        Awaitility.await().atMost(RELAY_TIMEOUT).pollInterval(Duration.ofMillis(500)).until(() -> {
            consumer.poll(Duration.ofMillis(500)).forEach(received::add);
            return received.stream().anyMatch(record -> booking.equals(record.key()));
        });
        // Collect a little longer so late duplicates are counted too.
        consumer.poll(Duration.ofSeconds(2)).forEach(received::add);
    }

    private Map<String, Long> deliveries(String... bookings) {
        Map<String, Long> counts = received.stream()
                .collect(Collectors.groupingBy(ConsumerRecord::key, Collectors.counting()));
        return List.of(bookings).stream()
                .collect(Collectors.toMap(Function.identity(), booking -> counts.getOrDefault(booking, 0L)));
    }

    private static String header(ConsumerRecord<String, String> record, String name) {
        var header = record.headers().lastHeader(name);
        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }
}
