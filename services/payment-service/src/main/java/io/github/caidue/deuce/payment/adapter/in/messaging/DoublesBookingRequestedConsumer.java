package io.github.caidue.deuce.payment.adapter.in.messaging;

import static io.github.caidue.deuce.payment.adapter.in.messaging.KafkaHeaders.header;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.payment.adapter.in.messaging.contract.DoublesBookingRequestedV1;
import io.github.caidue.deuce.payment.application.command.RecordPaymentRequestCommand;
import io.github.caidue.deuce.payment.application.command.RecordPaymentRequestUseCase;
import io.github.caidue.deuce.payment.domain.Share;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Anthology saga: learn what each player owes for the requested booking. */
@ApplicationScoped
public class DoublesBookingRequestedConsumer {

    static final String CONSUMER = "payment.record-request";

    private final Inbox inbox;
    private final RecordPaymentRequestUseCase recordRequest;
    private final ObjectMapper json;

    DoublesBookingRequestedConsumer(Inbox inbox, RecordPaymentRequestUseCase recordRequest, ObjectMapper json) {
        this.inbox = inbox;
        this.recordRequest = recordRequest;
        this.json = json;
    }

    @Incoming("doubles-booking-requested")
    @Transactional
    public void on(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!"DoublesBookingRequested.v1".equals(header(record, "eventType"))) {
            return;
        }
        DoublesBookingRequestedV1 event = json.readValue(record.value(), DoublesBookingRequestedV1.class);
        if (!ChoreographedSagas.includes(event.getSagaType()) || !inbox.firstDelivery(header(record, "id"), CONSUMER)) {
            return;
        }
        recordRequest.handle(new RecordPaymentRequestCommand(event.getBookingId(), event.getSagaType(),
                event.getParticipants().stream().map(p -> new Share(p.getPlayerId(), p.getShareCents())).toList()));
    }
}
