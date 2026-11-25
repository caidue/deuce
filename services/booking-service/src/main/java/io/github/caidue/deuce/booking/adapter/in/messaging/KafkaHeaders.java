package io.github.caidue.deuce.booking.adapter.in.messaging;

import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;

/** Headers written by the Debezium outbox event router: id, eventType, traceparent. */
final class KafkaHeaders {

    private KafkaHeaders() {}

    static String header(ConsumerRecord<?, ?> record, String name) {
        Header header = record.headers().lastHeader(name);
        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }
}
