package io.github.caidue.deuce.booking.adapter.in.messaging;

import static io.github.caidue.deuce.booking.adapter.in.messaging.KafkaHeaders.header;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.booking.adapter.in.messaging.contract.ConfirmBookingV1;
import io.github.caidue.deuce.booking.application.command.ConfirmDoublesBookingCommand;
import io.github.caidue.deuce.booking.application.command.ConfirmDoublesBookingUseCase;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.lib.inbox.Inbox;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Async orchestrated sagas (ADR 0012): confirm on command; DoublesBookingConfirmed or DoublesBookingFailed answer it. */
@ApplicationScoped
public class ConfirmBookingCommandConsumer {

    static final String CONSUMER = "booking.confirm-booking-command";

    private final Inbox inbox;
    private final ConfirmDoublesBookingUseCase confirmDoublesBooking;
    private final ObjectMapper json;

    ConfirmBookingCommandConsumer(Inbox inbox, ConfirmDoublesBookingUseCase confirmDoublesBooking, ObjectMapper json) {
        this.inbox = inbox;
        this.confirmDoublesBooking = confirmDoublesBooking;
        this.json = json;
    }

    @Incoming("confirm-booking-command")
    @Transactional
    public void on(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!"ConfirmBooking.v1".equals(header(record, "eventType")) || !inbox.firstDelivery(header(record, "id"), CONSUMER)) {
            return;
        }
        ConfirmBookingV1 command = json.readValue(record.value(), ConfirmBookingV1.class);
        confirmDoublesBooking.handle(new ConfirmDoublesBookingCommand(new BookingId(command.getBookingId())));
    }
}
