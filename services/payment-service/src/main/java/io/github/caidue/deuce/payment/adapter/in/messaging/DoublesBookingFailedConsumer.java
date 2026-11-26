package io.github.caidue.deuce.payment.adapter.in.messaging;

import static io.github.caidue.deuce.payment.adapter.in.messaging.KafkaHeaders.header;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.payment.adapter.in.messaging.contract.DoublesBookingFailedV1;
import io.github.caidue.deuce.payment.application.command.RefundBookingCommand;
import io.github.caidue.deuce.payment.application.command.RefundBookingUseCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Anthology saga, compensation: the booking failed, so refund what was charged and charge nothing more. */
@ApplicationScoped
public class DoublesBookingFailedConsumer {

    static final String CONSUMER = "payment.refund";

    private final Inbox inbox;
    private final RefundBookingUseCase refundBooking;
    private final ObjectMapper json;

    DoublesBookingFailedConsumer(Inbox inbox, RefundBookingUseCase refundBooking, ObjectMapper json) {
        this.inbox = inbox;
        this.refundBooking = refundBooking;
        this.json = json;
    }

    @Incoming("doubles-booking-failed")
    @Transactional
    public void on(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!"DoublesBookingFailed.v1".equals(header(record, "eventType"))) {
            return;
        }
        DoublesBookingFailedV1 event = json.readValue(record.value(), DoublesBookingFailedV1.class);
        if (!ChoreographedSagas.includes(event.getSagaType()) || !inbox.firstDelivery(header(record, "id"), CONSUMER)) {
            return;
        }
        refundBooking.handle(new RefundBookingCommand(event.getBookingId()));
    }
}
