package io.github.caidue.deuce.notification.adapter.in.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.notification.adapter.in.messaging.contract.BookingHeldV1;
import io.github.caidue.deuce.notification.application.command.NotifyCourtHeldCommand;
import io.github.caidue.deuce.notification.application.command.NotifyCourtHeldUseCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.jboss.logging.Logger;

/**
 * Consumes booking.events. Handles BookingHeld.v1 and ignores every other event type (tolerant reader).
 * Delivery is at least once; the inbox makes processing exactly once.
 */
@ApplicationScoped
public class BookingEventsConsumer {

    static final String HANDLED_TYPE = "BookingHeld.v1";
    static final String CONSUMER = "notification.court-held";
    private static final Logger LOG = Logger.getLogger(BookingEventsConsumer.class);

    private final Inbox inbox;
    private final NotifyCourtHeldUseCase notifyCourtHeld;
    private final ObjectMapper json;

    BookingEventsConsumer(Inbox inbox, NotifyCourtHeldUseCase notifyCourtHeld, ObjectMapper json) {
        this.inbox = inbox;
        this.notifyCourtHeld = notifyCourtHeld;
        this.json = json;
    }

    @Incoming("booking-events")
    @Transactional
    public void onBookingEvent(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!HANDLED_TYPE.equals(header(record, "eventType"))) {
            return;
        }
        String eventId = header(record, "id");
        if (!inbox.firstDelivery(eventId, CONSUMER)) {
            LOG.infof("Skipping duplicate delivery of event %s", eventId);
            return;
        }
        BookingHeldV1 event = json.readValue(record.value(), BookingHeldV1.class);
        notifyCourtHeld.handle(new NotifyCourtHeldCommand(event.getBookingId(), event.getPlayerId(),
                event.getCourtId(), event.getStartsAt(), event.getHoldExpiresAt()));
    }

    private static String header(ConsumerRecord<String, String> record, String name) {
        Header header = record.headers().lastHeader(name);
        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }
}
