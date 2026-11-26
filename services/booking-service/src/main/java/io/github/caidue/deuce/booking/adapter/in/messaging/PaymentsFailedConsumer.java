package io.github.caidue.deuce.booking.adapter.in.messaging;

import static io.github.caidue.deuce.booking.adapter.in.messaging.KafkaHeaders.header;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.booking.adapter.in.messaging.contract.PaymentsFailedV1;
import io.github.caidue.deuce.booking.application.command.FailDoublesBookingCommand;
import io.github.caidue.deuce.booking.application.command.FailDoublesBookingUseCase;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.lib.inbox.Inbox;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Anthology saga: a share was declined (payment-service refunded the others), so the booking fails. */
@ApplicationScoped
public class PaymentsFailedConsumer {

    static final String CONSUMER = "booking.fail-on-payments-failed";

    private final Inbox inbox;
    private final FailDoublesBookingUseCase useCase;
    private final ObjectMapper json;

    PaymentsFailedConsumer(Inbox inbox, FailDoublesBookingUseCase useCase, ObjectMapper json) {
        this.inbox = inbox;
        this.useCase = useCase;
        this.json = json;
    }

    @Incoming("payments-failed")
    @Transactional
    public void on(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!"PaymentsFailed.v1".equals(header(record, "eventType"))) {
            return;
        }
        PaymentsFailedV1 event = json.readValue(record.value(), PaymentsFailedV1.class);
        if (!ChoreographedSagas.includes(event.getSagaType()) || !inbox.firstDelivery(header(record, "id"), CONSUMER)) {
            return;   // orchestrated variants are driven by saga-orchestrator; duplicates are dropped
        }
        useCase.handle(new FailDoublesBookingCommand(new BookingId(event.getBookingId()), "PAYMENT_DECLINED"));
    }
}
