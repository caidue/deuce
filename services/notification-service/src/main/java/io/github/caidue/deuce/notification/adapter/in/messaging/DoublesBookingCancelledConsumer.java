package io.github.caidue.deuce.notification.adapter.in.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.notification.adapter.in.messaging.contract.DoublesBookingCancelledV1;
import io.github.caidue.deuce.notification.application.command.NotifyCancelledCommand;
import io.github.caidue.deuce.notification.application.command.NotifyCancelledUseCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Consumes DoublesBookingCancelled.v1 from booking.events; other event types are skipped, the inbox drops redeliveries. */
@ApplicationScoped
public class DoublesBookingCancelledConsumer {

    static final String HANDLED_TYPE = "DoublesBookingCancelled.v1";
    static final String CONSUMER = "notification.doubles-cancelled";

    private final Inbox inbox;
    private final NotifyCancelledUseCase useCase;
    private final ObjectMapper json;

    DoublesBookingCancelledConsumer(Inbox inbox, NotifyCancelledUseCase useCase, ObjectMapper json) {
        this.inbox = inbox;
        this.useCase = useCase;
        this.json = json;
    }

    @Incoming("doubles-booking-cancelled")
    @Transactional
    public void onDoublesBookingCancelled(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!HANDLED_TYPE.equals(EventHeaders.header(record, "eventType"))
                || !inbox.firstDelivery(EventHeaders.header(record, "id"), CONSUMER)) {
            return;
        }
        DoublesBookingCancelledV1 event = json.readValue(record.value(), DoublesBookingCancelledV1.class);
        useCase.handle(new NotifyCancelledCommand(event.getBookingId(), event.getPlayerIds(), event.getCourtId(),
                event.getStartsAt(), "RAINED_OUT".equals(event.getReason())));
    }
}
