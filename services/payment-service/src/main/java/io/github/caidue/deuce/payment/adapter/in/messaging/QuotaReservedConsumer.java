package io.github.caidue.deuce.payment.adapter.in.messaging;

import static io.github.caidue.deuce.payment.adapter.in.messaging.KafkaHeaders.header;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.payment.adapter.in.messaging.contract.QuotaReservedV1;
import io.github.caidue.deuce.payment.application.command.RecordQuotaReservedCommand;
import io.github.caidue.deuce.payment.application.command.RecordQuotaReservedUseCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Anthology saga, step 3: quota is reserved, so charge the shares. */
@ApplicationScoped
public class QuotaReservedConsumer {

    static final String CONSUMER = "payment.charge-shares";

    private final Inbox inbox;
    private final RecordQuotaReservedUseCase recordQuotaReserved;
    private final ObjectMapper json;

    QuotaReservedConsumer(Inbox inbox, RecordQuotaReservedUseCase recordQuotaReserved, ObjectMapper json) {
        this.inbox = inbox;
        this.recordQuotaReserved = recordQuotaReserved;
        this.json = json;
    }

    @Incoming("quota-reserved")
    @Transactional
    public void on(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!"QuotaReserved.v1".equals(header(record, "eventType"))) {
            return;
        }
        QuotaReservedV1 event = json.readValue(record.value(), QuotaReservedV1.class);
        if (!ChoreographedSagas.includes(event.getSagaType()) || !inbox.firstDelivery(header(record, "id"), CONSUMER)) {
            return;
        }
        recordQuotaReserved.handle(new RecordQuotaReservedCommand(event.getBookingId(), event.getSagaType()));
    }
}
