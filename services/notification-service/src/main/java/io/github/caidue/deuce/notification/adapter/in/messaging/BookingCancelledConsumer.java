package io.github.caidue.deuce.notification.adapter.in.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.notification.adapter.in.messaging.contract.BookingCancelledV1;
import io.github.caidue.deuce.notification.application.command.NotifyCancelledCommand;
import io.github.caidue.deuce.notification.application.command.NotifyCancelledUseCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.util.List;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Consumes BookingCancelled.v1 (singles) from booking.events. It carries no reason, so a player's own cancellation and a rain-out read the same. */
@ApplicationScoped
public class BookingCancelledConsumer {

    static final String HANDLED_TYPE = "BookingCancelled.v1";
    static final String CONSUMER = "notification.cancelled";

    private final Inbox inbox;
    private final NotifyCancelledUseCase useCase;
    private final ObjectMapper json;

    BookingCancelledConsumer(Inbox inbox, NotifyCancelledUseCase useCase, ObjectMapper json) {
        this.inbox = inbox;
        this.useCase = useCase;
        this.json = json;
    }

    @Incoming("booking-cancelled")
    @Transactional
    public void onBookingCancelled(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!HANDLED_TYPE.equals(EventHeaders.header(record, "eventType"))
                || !inbox.firstDelivery(EventHeaders.header(record, "id"), CONSUMER)) {
            return;
        }
        BookingCancelledV1 event = json.readValue(record.value(), BookingCancelledV1.class);
        useCase.handle(new NotifyCancelledCommand(event.getBookingId(), List.of(event.getPlayerId()), event.getCourtId(),
                event.getStartsAt(), false));
    }
}
