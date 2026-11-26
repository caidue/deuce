package io.github.caidue.deuce.player.adapter.in.messaging;

import static io.github.caidue.deuce.player.adapter.in.messaging.KafkaHeaders.header;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.player.adapter.in.messaging.contract.DoublesBookingCancelledV1;
import io.github.caidue.deuce.player.application.command.ReleaseQuotaCommand;
import io.github.caidue.deuce.player.application.command.ReleaseQuotaUseCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** A confirmed doubles booking was cancelled (rain, ADR 0013): give the quota back. Every saga type. */
@ApplicationScoped
public class DoublesBookingCancelledConsumer {

    static final String CONSUMER = "player.release-cancelled";

    private final Inbox inbox;
    private final ReleaseQuotaUseCase releaseQuota;
    private final ObjectMapper json;

    DoublesBookingCancelledConsumer(Inbox inbox, ReleaseQuotaUseCase releaseQuota, ObjectMapper json) {
        this.inbox = inbox;
        this.releaseQuota = releaseQuota;
        this.json = json;
    }

    @Incoming("doubles-booking-cancelled")
    @Transactional
    public void on(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!"DoublesBookingCancelled.v1".equals(header(record, "eventType"))
                || !inbox.firstDelivery(header(record, "id"), CONSUMER)) {
            return;
        }
        DoublesBookingCancelledV1 event = json.readValue(record.value(), DoublesBookingCancelledV1.class);
        releaseQuota.handle(new ReleaseQuotaCommand(event.getBookingId()));
    }
}
