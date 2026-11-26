package io.github.caidue.deuce.payment.adapter.in.messaging;

import static io.github.caidue.deuce.payment.adapter.in.messaging.KafkaHeaders.header;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.payment.adapter.in.messaging.contract.ChargeSharesV1;
import io.github.caidue.deuce.payment.application.command.ChargeSharesCommand;
import io.github.caidue.deuce.payment.application.command.ChargeSharesUseCase;
import io.github.caidue.deuce.payment.domain.Share;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Async orchestrated sagas (ADR 0012): charge every share on command; PaymentsCompleted or PaymentsFailed answer it. */
@ApplicationScoped
public class ChargeSharesCommandConsumer {

    static final String CONSUMER = "payment.charge-shares-command";

    private final Inbox inbox;
    private final ChargeSharesUseCase chargeShares;
    private final ObjectMapper json;

    ChargeSharesCommandConsumer(Inbox inbox, ChargeSharesUseCase chargeShares, ObjectMapper json) {
        this.inbox = inbox;
        this.chargeShares = chargeShares;
        this.json = json;
    }

    @Incoming("charge-shares-command")
    @Transactional
    public void on(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!"ChargeShares.v1".equals(header(record, "eventType")) || !inbox.firstDelivery(header(record, "id"), CONSUMER)) {
            return;
        }
        ChargeSharesV1 command = json.readValue(record.value(), ChargeSharesV1.class);
        chargeShares.handle(new ChargeSharesCommand(command.getBookingId(), command.getSagaType(),
                command.getShares().stream().map(s -> new Share(s.getPlayerId(), s.getAmountCents())).toList()));
    }
}
