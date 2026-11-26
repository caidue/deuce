package io.github.caidue.deuce.player.adapter.in.messaging;

import static io.github.caidue.deuce.player.adapter.in.messaging.KafkaHeaders.header;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.player.adapter.in.messaging.contract.DoublesBookingFailedV1;
import io.github.caidue.deuce.player.application.command.ReleaseQuotaCommand;
import io.github.caidue.deuce.player.application.command.ReleaseQuotaUseCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Anthology saga, compensation: the booking failed, so give the quota back. */
@ApplicationScoped
public class DoublesBookingFailedConsumer {

    static final String CONSUMER = "player.release-quota";

    private final Inbox inbox;
    private final ReleaseQuotaUseCase releaseQuota;
    private final ObjectMapper json;

    DoublesBookingFailedConsumer(Inbox inbox, ReleaseQuotaUseCase releaseQuota, ObjectMapper json) {
        this.inbox = inbox;
        this.releaseQuota = releaseQuota;
        this.json = json;
    }

    @Incoming("doubles-booking-failed")
    @Transactional
    public void on(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!"DoublesBookingFailed.v1".equals(header(record, "eventType"))) {
            return;
        }
        DoublesBookingFailedV1 event = json.readValue(record.value(), DoublesBookingFailedV1.class);
        if (!ChoreographedSagas.includes(event.getSagaType()) || !inbox.firstDelivery(header(record, "id"), CONSUMER)) {
            return;
        }
        releaseQuota.handle(new ReleaseQuotaCommand(event.getBookingId()));
    }
}
