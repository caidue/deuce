package io.github.caidue.deuce.player.adapter.in.messaging;

import static io.github.caidue.deuce.player.adapter.in.messaging.KafkaHeaders.header;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.player.adapter.in.messaging.contract.DoublesBookingRequestedV1;
import io.github.caidue.deuce.player.adapter.in.messaging.contract.Participant;
import io.github.caidue.deuce.player.application.command.ReserveQuotaCommand;
import io.github.caidue.deuce.player.application.command.ReserveQuotaUseCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Anthology saga, step 2: a doubles booking was requested, so reserve the players' quota. */
@ApplicationScoped
public class DoublesBookingRequestedConsumer {

    static final String CONSUMER = "player.reserve-quota";

    private final Inbox inbox;
    private final ReserveQuotaUseCase reserveQuota;
    private final ObjectMapper json;

    DoublesBookingRequestedConsumer(Inbox inbox, ReserveQuotaUseCase reserveQuota, ObjectMapper json) {
        this.inbox = inbox;
        this.reserveQuota = reserveQuota;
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
            return;   // other saga variants call the REST API; duplicates are dropped
        }
        reserveQuota.handle(new ReserveQuotaCommand(event.getBookingId(),
                event.getParticipants().stream().map(Participant::getPlayerId).toList(), event.getEndsAt(),
                event.getSagaType()));
    }
}
