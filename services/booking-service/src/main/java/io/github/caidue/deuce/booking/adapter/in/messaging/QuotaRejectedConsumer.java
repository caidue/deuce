package io.github.caidue.deuce.booking.adapter.in.messaging;

import static io.github.caidue.deuce.booking.adapter.in.messaging.KafkaHeaders.header;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.booking.adapter.in.messaging.contract.QuotaRejectedV1;
import io.github.caidue.deuce.booking.application.command.FailDoublesBookingCommand;
import io.github.caidue.deuce.booking.application.command.FailDoublesBookingUseCase;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.lib.inbox.Inbox;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Anthology saga: a player may not book, so the booking fails (and its hold is released). */
@ApplicationScoped
public class QuotaRejectedConsumer {

    static final String CONSUMER = "booking.fail-on-quota-rejected";

    private final Inbox inbox;
    private final FailDoublesBookingUseCase useCase;
    private final ObjectMapper json;

    QuotaRejectedConsumer(Inbox inbox, FailDoublesBookingUseCase useCase, ObjectMapper json) {
        this.inbox = inbox;
        this.useCase = useCase;
        this.json = json;
    }

    @Incoming("quota-rejected")
    @Transactional
    public void on(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!"QuotaRejected.v1".equals(header(record, "eventType"))) {
            return;
        }
        QuotaRejectedV1 event = json.readValue(record.value(), QuotaRejectedV1.class);
        if (!ChoreographedSagas.includes(event.getSagaType()) || !inbox.firstDelivery(header(record, "id"), CONSUMER)) {
            return;   // orchestrated variants are driven by saga-orchestrator; duplicates are dropped
        }
        useCase.handle(new FailDoublesBookingCommand(new BookingId(event.getBookingId()), "QUOTA_REJECTED"));
    }
}
