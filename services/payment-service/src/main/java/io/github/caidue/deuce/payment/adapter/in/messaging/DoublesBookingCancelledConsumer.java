package io.github.caidue.deuce.payment.adapter.in.messaging;

import static io.github.caidue.deuce.payment.adapter.in.messaging.KafkaHeaders.header;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.payment.adapter.in.messaging.contract.DoublesBookingCancelledV1;
import io.github.caidue.deuce.payment.application.command.RefundBookingCommand;
import io.github.caidue.deuce.payment.application.command.RefundBookingUseCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** A confirmed doubles booking was cancelled (rain, ADR 0013): refund every share. Every saga type. */
@ApplicationScoped
public class DoublesBookingCancelledConsumer {

    static final String CONSUMER = "payment.refund-cancelled";

    private final Inbox inbox;
    private final RefundBookingUseCase refundBooking;
    private final ObjectMapper json;

    DoublesBookingCancelledConsumer(Inbox inbox, RefundBookingUseCase refundBooking, ObjectMapper json) {
        this.inbox = inbox;
        this.refundBooking = refundBooking;
        this.json = json;
    }

    @Incoming("doubles-booking-cancelled")
    @Transactional
    public void on(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!"DoublesBookingCancelled.v1".equals(header(record, "eventType"))
                || !inbox.firstDelivery(header(record, "id"), CONSUMER)) {
            return;
        }
        DoublesBookingCancelledV1 event = json.readValue(record.value(), DoublesBookingCancelledV1.class);
        refundBooking.handle(new RefundBookingCommand(event.getBookingId()));
    }
}
