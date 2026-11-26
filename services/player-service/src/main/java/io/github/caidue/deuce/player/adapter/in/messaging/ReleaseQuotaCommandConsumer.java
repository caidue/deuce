package io.github.caidue.deuce.player.adapter.in.messaging;

import static io.github.caidue.deuce.player.adapter.in.messaging.KafkaHeaders.header;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.player.adapter.in.messaging.contract.ReleaseQuotaV1;
import io.github.caidue.deuce.player.application.command.ReleaseQuotaCommand;
import io.github.caidue.deuce.player.application.command.ReleaseQuotaUseCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Async orchestrated sagas, compensation (ADR 0012): release the quota on command. */
@ApplicationScoped
public class ReleaseQuotaCommandConsumer {

    static final String CONSUMER = "player.release-quota-command";

    private final Inbox inbox;
    private final ReleaseQuotaUseCase releaseQuota;
    private final ObjectMapper json;

    ReleaseQuotaCommandConsumer(Inbox inbox, ReleaseQuotaUseCase releaseQuota, ObjectMapper json) {
        this.inbox = inbox;
        this.releaseQuota = releaseQuota;
        this.json = json;
    }

    @Incoming("release-quota-command")
    @Transactional
    public void on(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!"ReleaseQuota.v1".equals(header(record, "eventType")) || !inbox.firstDelivery(header(record, "id"), CONSUMER)) {
            return;
        }
        ReleaseQuotaV1 command = json.readValue(record.value(), ReleaseQuotaV1.class);
        releaseQuota.handle(new ReleaseQuotaCommand(command.getBookingId()));
    }
}
