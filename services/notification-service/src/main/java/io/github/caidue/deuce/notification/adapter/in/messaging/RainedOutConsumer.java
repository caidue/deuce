package io.github.caidue.deuce.notification.adapter.in.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.notification.adapter.in.messaging.contract.BookingRainedOutV1;
import io.github.caidue.deuce.notification.application.command.NotifyRainedOutCommand;
import io.github.caidue.deuce.notification.application.command.NotifyRainedOutUseCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Consumes BookingRainedOut.v1 from booking.events (ADR 0013); other event types are skipped, the inbox drops redeliveries. */
@ApplicationScoped
public class RainedOutConsumer {

    static final String HANDLED_TYPE = "BookingRainedOut.v1";
    static final String CONSUMER = "notification.rained-out";

    private final Inbox inbox;
    private final NotifyRainedOutUseCase useCase;
    private final ObjectMapper json;

    RainedOutConsumer(Inbox inbox, NotifyRainedOutUseCase useCase, ObjectMapper json) {
        this.inbox = inbox;
        this.useCase = useCase;
        this.json = json;
    }

    @Incoming("rained-out")
    @Transactional
    public void onBookingRainedOut(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!HANDLED_TYPE.equals(EventHeaders.header(record, "eventType"))
                || !inbox.firstDelivery(EventHeaders.header(record, "id"), CONSUMER)) {
            return;
        }
        BookingRainedOutV1 event = json.readValue(record.value(), BookingRainedOutV1.class);
        useCase.handle(new NotifyRainedOutCommand(event.getBookingId(), event.getPlayerIds(), event.getCourtId(), event.getStartsAt()));
    }
}
