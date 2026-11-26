package io.github.caidue.deuce.booking.adapter.in.messaging;

import static io.github.caidue.deuce.booking.adapter.in.messaging.KafkaHeaders.header;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.booking.adapter.in.messaging.contract.PaymentsCompletedV1;
import io.github.caidue.deuce.booking.application.command.ConfirmDoublesBookingCommand;
import io.github.caidue.deuce.booking.application.command.ConfirmDoublesBookingUseCase;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.lib.inbox.Inbox;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Anthology saga, step 4: every share is paid, so confirm (or fail with HOLD_EXPIRED). */
@ApplicationScoped
public class PaymentsCompletedConsumer {

    static final String CONSUMER = "booking.confirm-on-payments-completed";

    private final Inbox inbox;
    private final ConfirmDoublesBookingUseCase useCase;
    private final ObjectMapper json;

    PaymentsCompletedConsumer(Inbox inbox, ConfirmDoublesBookingUseCase useCase, ObjectMapper json) {
        this.inbox = inbox;
        this.useCase = useCase;
        this.json = json;
    }

    @Incoming("payments-completed")
    @Transactional
    public void on(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!"PaymentsCompleted.v1".equals(header(record, "eventType"))) {
            return;
        }
        PaymentsCompletedV1 event = json.readValue(record.value(), PaymentsCompletedV1.class);
        if (!ChoreographedSagas.includes(event.getSagaType()) || !inbox.firstDelivery(header(record, "id"), CONSUMER)) {
            return;   // orchestrated variants are driven by saga-orchestrator; duplicates are dropped
        }
        useCase.handle(new ConfirmDoublesBookingCommand(new BookingId(event.getBookingId())));
    }
}
