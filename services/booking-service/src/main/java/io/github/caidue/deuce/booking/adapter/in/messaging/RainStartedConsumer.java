package io.github.caidue.deuce.booking.adapter.in.messaging;

import static io.github.caidue.deuce.booking.adapter.in.messaging.KafkaHeaders.header;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.booking.adapter.in.messaging.contract.RainStartedV1;
import io.github.caidue.deuce.booking.application.command.RainOutBookingsCommand;
import io.github.caidue.deuce.booking.application.command.RainOutBookingsUseCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** weather-service says it rains (ADR 0013): rain out the outdoor bookings in that window. */
@ApplicationScoped
public class RainStartedConsumer {

    static final String CONSUMER = "booking.rain-out";

    private final Inbox inbox;
    private final RainOutBookingsUseCase rainOut;
    private final ObjectMapper json;

    RainStartedConsumer(Inbox inbox, RainOutBookingsUseCase rainOut, ObjectMapper json) {
        this.inbox = inbox;
        this.rainOut = rainOut;
        this.json = json;
    }

    @Incoming("rain-started")
    @Transactional
    public void on(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!"RainStarted.v1".equals(header(record, "eventType")) || !inbox.firstDelivery(header(record, "id"), CONSUMER)) {
            return;
        }
        RainStartedV1 rain = json.readValue(record.value(), RainStartedV1.class);
        rainOut.handle(new RainOutBookingsCommand(rain.getStartsAt(), rain.getEndsAt()));
    }
}
