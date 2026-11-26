package io.github.caidue.deuce.notification.adapter.in.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.notification.adapter.in.messaging.contract.BookingMovedIndoorsV1;
import io.github.caidue.deuce.notification.application.command.NotifyMovedIndoorsCommand;
import io.github.caidue.deuce.notification.application.command.NotifyMovedIndoorsUseCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Consumes BookingMovedIndoors.v1 from booking.events (ADR 0013); other event types are skipped, the inbox drops redeliveries. */
@ApplicationScoped
public class MovedIndoorsConsumer {

    static final String HANDLED_TYPE = "BookingMovedIndoors.v1";
    static final String CONSUMER = "notification.moved-indoors";

    private final Inbox inbox;
    private final NotifyMovedIndoorsUseCase useCase;
    private final ObjectMapper json;

    MovedIndoorsConsumer(Inbox inbox, NotifyMovedIndoorsUseCase useCase, ObjectMapper json) {
        this.inbox = inbox;
        this.useCase = useCase;
        this.json = json;
    }

    @Incoming("moved-indoors")
    @Transactional
    public void onBookingMovedIndoors(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!HANDLED_TYPE.equals(EventHeaders.header(record, "eventType"))
                || !inbox.firstDelivery(EventHeaders.header(record, "id"), CONSUMER)) {
            return;
        }
        BookingMovedIndoorsV1 event = json.readValue(record.value(), BookingMovedIndoorsV1.class);
        useCase.handle(new NotifyMovedIndoorsCommand(event.getBookingId(), event.getPlayerIds(), event.getFromCourtId(),
                event.getCourtId(), event.getStartsAt()));
    }
}
