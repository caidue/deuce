package io.github.caidue.deuce.player.adapter.in.messaging;

import static io.github.caidue.deuce.player.adapter.in.messaging.KafkaHeaders.header;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.player.adapter.in.messaging.contract.ReserveQuotaV1;
import io.github.caidue.deuce.player.application.command.ReserveQuotaCommand;
import io.github.caidue.deuce.player.application.command.ReserveQuotaUseCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Async orchestrated sagas (ADR 0012): reserve quota on command; QuotaReserved or QuotaRejected answer it. */
@ApplicationScoped
public class ReserveQuotaCommandConsumer {

    static final String CONSUMER = "player.reserve-quota-command";

    private final Inbox inbox;
    private final ReserveQuotaUseCase reserveQuota;
    private final ObjectMapper json;

    ReserveQuotaCommandConsumer(Inbox inbox, ReserveQuotaUseCase reserveQuota, ObjectMapper json) {
        this.inbox = inbox;
        this.reserveQuota = reserveQuota;
        this.json = json;
    }

    @Incoming("reserve-quota-command")
    @Transactional
    public void on(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!"ReserveQuota.v1".equals(header(record, "eventType")) || !inbox.firstDelivery(header(record, "id"), CONSUMER)) {
            return;
        }
        ReserveQuotaV1 command = json.readValue(record.value(), ReserveQuotaV1.class);
        reserveQuota.handle(new ReserveQuotaCommand(command.getBookingId(), command.getPlayerIds(), command.getSlotEndsAt(),
                command.getSagaType()));
    }
}
