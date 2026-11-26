package io.github.caidue.deuce.orchestrator.adapter.in.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.orchestrator.adapter.in.messaging.contract.DoublesBookingConfirmedV1;
import io.github.caidue.deuce.orchestrator.adapter.in.messaging.contract.DoublesBookingFailedV1;
import io.github.caidue.deuce.orchestrator.adapter.in.messaging.contract.PaymentsCompletedV1;
import io.github.caidue.deuce.orchestrator.adapter.in.messaging.contract.PaymentsFailedV1;
import io.github.caidue.deuce.orchestrator.adapter.in.messaging.contract.QuotaRejectedV1;
import io.github.caidue.deuce.orchestrator.adapter.in.messaging.contract.QuotaReservedV1;
import io.github.caidue.deuce.orchestrator.application.command.ForwardReplyCommand;
import io.github.caidue.deuce.orchestrator.application.command.ForwardReplyUseCase;
import io.github.caidue.deuce.orchestrator.application.saga.Reply;
import jakarta.enterprise.context.ApplicationScoped;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/**
 * The participants' events, read as answers to the async sagas' commands (ADR 0012). Only events of the async
 * orchestrated saga types are forwarded; the running saga ignores answers it already has.
 */
@ApplicationScoped
class ReplyConsumer {

    static final Set<String> ASYNC_ORCHESTRATED = Set.of("fantasy-fiction", "parallel");

    private final ForwardReplyUseCase forwardReply;
    private final ObjectMapper json;

    ReplyConsumer(ForwardReplyUseCase forwardReply, ObjectMapper json) {
        this.forwardReply = forwardReply;
        this.json = json;
    }

    @Incoming("player-replies")
    public void onPlayerEvent(ConsumerRecord<String, String> record) throws JsonProcessingException {
        String type = header(record, "eventType");
        Optional<Answer> answer = switch (type == null ? "" : type) {
            case "QuotaReserved.v1" -> {
                QuotaReservedV1 event = json.readValue(record.value(), QuotaReservedV1.class);
                yield answer(event.getSagaType(), event.getBookingId(), "QuotaReserved", null);
            }
            case "QuotaRejected.v1" -> {
                QuotaRejectedV1 event = json.readValue(record.value(), QuotaRejectedV1.class);
                yield answer(event.getSagaType(), event.getBookingId(), "QuotaRejected", event.getReason());
            }
            default -> Optional.empty();
        };
        answer.ifPresent(a -> forwardReply.handle(new ForwardReplyCommand(a.sagaType(), a.bookingId(), a.reply())));
    }

    @Incoming("payment-replies")
    public void onPaymentEvent(ConsumerRecord<String, String> record) throws JsonProcessingException {
        String type = header(record, "eventType");
        Optional<Answer> answer = switch (type == null ? "" : type) {
            case "PaymentsCompleted.v1" -> {
                PaymentsCompletedV1 event = json.readValue(record.value(), PaymentsCompletedV1.class);
                yield answer(event.getSagaType(), event.getBookingId(), "PaymentsCompleted", null);
            }
            case "PaymentsFailed.v1" -> {
                PaymentsFailedV1 event = json.readValue(record.value(), PaymentsFailedV1.class);
                yield answer(event.getSagaType(), event.getBookingId(), "PaymentsFailed", event.getReason());
            }
            default -> Optional.empty();
        };
        answer.ifPresent(a -> forwardReply.handle(new ForwardReplyCommand(a.sagaType(), a.bookingId(), a.reply())));
    }

    @Incoming("booking-replies")
    public void onBookingEvent(ConsumerRecord<String, String> record) throws JsonProcessingException {
        String type = header(record, "eventType");
        Optional<Answer> answer = switch (type == null ? "" : type) {
            case "DoublesBookingConfirmed.v1" -> {
                DoublesBookingConfirmedV1 event = json.readValue(record.value(), DoublesBookingConfirmedV1.class);
                yield answer(event.getSagaType(), event.getBookingId(), "DoublesBookingConfirmed", null);
            }
            case "DoublesBookingFailed.v1" -> {
                DoublesBookingFailedV1 event = json.readValue(record.value(), DoublesBookingFailedV1.class);
                yield answer(event.getSagaType(), event.getBookingId(), "DoublesBookingFailed", event.getReason());
            }
            default -> Optional.empty();
        };
        answer.ifPresent(a -> forwardReply.handle(new ForwardReplyCommand(a.sagaType(), a.bookingId(), a.reply())));
    }

    private record Answer(String sagaType, UUID bookingId, Reply reply) {}

    private static Optional<Answer> answer(String sagaType, UUID bookingId, String type, String reason) {
        return ASYNC_ORCHESTRATED.contains(sagaType)
                ? Optional.of(new Answer(sagaType, bookingId, new Reply(type, reason)))
                : Optional.empty();
    }

    private static String header(ConsumerRecord<?, ?> record, String name) {
        Header header = record.headers().lastHeader(name);
        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }
}
