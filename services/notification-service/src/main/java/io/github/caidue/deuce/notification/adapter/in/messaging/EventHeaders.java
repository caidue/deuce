package io.github.caidue.deuce.notification.adapter.in.messaging;

import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;

/** The headers Debezium's outbox router writes: {@code id} and {@code eventType}. */
final class EventHeaders {

    private EventHeaders() {}

    static String header(ConsumerRecord<String, String> record, String name) {
        Header header = record.headers().lastHeader(name);
        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }
}
