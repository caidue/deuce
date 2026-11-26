package io.github.caidue.deuce.coaching.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.awaitility.Awaitility;
import org.eclipse.microprofile.config.ConfigProvider;

/** Reads lab.saga-steps (ADR 0011) and lists a saga's steps as {@code STEP} or {@code STEP:REJECTED}. */
final class SagaStepsProbe implements AutoCloseable {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final KafkaConsumer<String, String> consumer;
    private final List<ConsumerRecord<String, String>> seen = new ArrayList<>();

    SagaStepsProbe() {
        consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                ConfigProvider.getConfig().getValue("kafka.bootstrap.servers", String.class),
                ConsumerConfig.GROUP_ID_CONFIG, "saga-steps-probe-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"),
                new StringDeserializer(), new StringDeserializer());
        consumer.subscribe(List.of("lab.saga-steps"));
    }

    /** Waits until the saga reported exactly these steps, in this order, and nothing more for a moment. */
    void awaitExactly(Object sagaId, String... steps) {
        Awaitility.await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            consumer.poll(Duration.ofMillis(200)).forEach(seen::add);
            assertThat(steps(sagaId.toString())).containsExactly(steps);
        });
        consumer.poll(Duration.ofMillis(500)).forEach(seen::add);   // a late duplicate would show up here
        assertThat(steps(sagaId.toString())).as("no step reported twice").containsExactly(steps);
    }

    private List<String> steps(String sagaId) {
        return seen.stream().filter(record -> sagaId.equals(record.key())).map(record -> {
            try {
                JsonNode step = JSON.readTree(record.value());
                return step.get("step").asText() + ("REJECTED".equals(step.get("outcome").asText()) ? ":REJECTED" : "");
            } catch (Exception e) {
                throw new UncheckedIOException(new java.io.IOException(e));
            }
        }).toList();
    }

    @Override
    public void close() {
        consumer.close();
    }
}
