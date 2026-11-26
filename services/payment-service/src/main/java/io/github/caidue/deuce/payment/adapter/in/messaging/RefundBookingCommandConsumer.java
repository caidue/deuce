package io.github.caidue.deuce.payment.adapter.in.messaging;

import static io.github.caidue.deuce.payment.adapter.in.messaging.KafkaHeaders.header;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.payment.adapter.in.messaging.contract.RefundBookingV1;
import io.github.caidue.deuce.payment.application.command.RefundBookingCommand;
import io.github.caidue.deuce.payment.application.command.RefundBookingUseCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Async orchestrated sagas, compensation (ADR 0012): refund the booking on command. */
@ApplicationScoped
public class RefundBookingCommandConsumer {

    static final String CONSUMER = "payment.refund-booking-command";

    private final Inbox inbox;
    private final RefundBookingUseCase refundBooking;
    private final ObjectMapper json;

    RefundBookingCommandConsumer(Inbox inbox, RefundBookingUseCase refundBooking, ObjectMapper json) {
        this.inbox = inbox;
        this.refundBooking = refundBooking;
        this.json = json;
    }

    @Incoming("refund-booking-command")
    @Transactional
    public void on(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!"RefundBooking.v1".equals(header(record, "eventType")) || !inbox.firstDelivery(header(record, "id"), CONSUMER)) {
            return;
        }
        RefundBookingV1 command = json.readValue(record.value(), RefundBookingV1.class);
        refundBooking.handle(new RefundBookingCommand(command.getBookingId()));
    }
}
