package io.github.caidue.deuce.booking.adapter.in.messaging;

import static io.github.caidue.deuce.booking.adapter.in.messaging.KafkaHeaders.header;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.booking.adapter.in.messaging.contract.FailBookingV1;
import io.github.caidue.deuce.booking.application.command.FailDoublesBookingCommand;
import io.github.caidue.deuce.booking.application.command.FailDoublesBookingUseCase;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.lib.inbox.Inbox;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Async orchestrated sagas, compensation (ADR 0012): fail the booking on command; DoublesBookingFailed answers it. */
@ApplicationScoped
public class FailBookingCommandConsumer {

    static final String CONSUMER = "booking.fail-booking-command";

    private final Inbox inbox;
    private final FailDoublesBookingUseCase failDoublesBooking;
    private final ObjectMapper json;

    FailBookingCommandConsumer(Inbox inbox, FailDoublesBookingUseCase failDoublesBooking, ObjectMapper json) {
        this.inbox = inbox;
        this.failDoublesBooking = failDoublesBooking;
        this.json = json;
    }

    @Incoming("fail-booking-command")
    @Transactional
    public void on(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!"FailBooking.v1".equals(header(record, "eventType")) || !inbox.firstDelivery(header(record, "id"), CONSUMER)) {
            return;
        }
        FailBookingV1 command = json.readValue(record.value(), FailBookingV1.class);
        failDoublesBooking.handle(new FailDoublesBookingCommand(new BookingId(command.getBookingId()), command.getReason()));
    }
}
