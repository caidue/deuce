package io.github.caidue.deuce.orchestrator.adapter.out.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.orchestrator.adapter.out.messaging.contract.ChargeSharesV1;
import io.github.caidue.deuce.orchestrator.adapter.out.messaging.contract.ConfirmBookingV1;
import io.github.caidue.deuce.orchestrator.adapter.out.messaging.contract.FailBookingV1;
import io.github.caidue.deuce.orchestrator.adapter.out.messaging.contract.RefundBookingV1;
import io.github.caidue.deuce.orchestrator.adapter.out.messaging.contract.ReleaseQuotaV1;
import io.github.caidue.deuce.orchestrator.adapter.out.messaging.contract.ReserveQuotaV1;
import io.github.caidue.deuce.orchestrator.adapter.out.messaging.contract.Share;
import io.github.caidue.deuce.orchestrator.application.command.port.ParticipantCommands;
import io.github.caidue.deuce.orchestrator.application.saga.AsyncSagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.ParticipantCommand;
import io.smallrye.reactive.messaging.MutinyEmitter;
import io.smallrye.reactive.messaging.kafka.api.OutgoingKafkaRecordMetadata;
import jakarta.enterprise.context.ApplicationScoped;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.apache.kafka.common.header.internals.RecordHeaders;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Message;

/**
 * Sends the async sagas' commands to {@code <participant>.commands} (contracts/commands, ADR 0012), key = booking id,
 * headers {@code id} and {@code eventType} like the participants' own events. The orchestrator has no database and
 * so no outbox: it waits until Kafka acknowledged the record, and Temporal retries the activity otherwise. The id is
 * derived from saga and command, so a retried command is the same message to the participant's inbox.
 */
@ApplicationScoped
class KafkaParticipantCommands implements ParticipantCommands {

    private final MutinyEmitter<String> player;
    private final MutinyEmitter<String> payment;
    private final MutinyEmitter<String> booking;
    private final ObjectMapper json;
    private final Clock clock;

    KafkaParticipantCommands(@Channel("player-commands") MutinyEmitter<String> player,
                             @Channel("payment-commands") MutinyEmitter<String> payment,
                             @Channel("booking-commands") MutinyEmitter<String> booking, ObjectMapper json, Clock clock) {
        this.player = player;
        this.payment = payment;
        this.booking = booking;
        this.json = json;
        this.clock = clock;
    }

    @Override
    public void send(ParticipantCommand command, AsyncSagaRequest request, String reason) {
        Outgoing outgoing = outgoing(command, request, reason, clock.instant());
        MutinyEmitter<String> emitter = switch (outgoing.participant()) {
            case "player" -> player;
            case "payment" -> payment;
            default -> booking;
        };
        send(emitter, outgoing.type(), request, outgoing.payload());
    }

    /** A command as it goes on the wire: its participant, its type ({@code eventType} header) and its contract body. */
    record Outgoing(String participant, String type, Object payload) {}

    /** The mapping from a saga's command to its contract; also replayed by the Pact provider verification. */
    static Outgoing outgoing(ParticipantCommand command, AsyncSagaRequest request, String reason, Instant now) {
        return switch (command) {
            case RESERVE_QUOTA -> new Outgoing("player", "ReserveQuota.v1", new ReserveQuotaV1()
                    .withBookingId(request.bookingId()).withSagaType(request.sagaType())
                    .withPlayerIds(request.playerIds()).withSlotEndsAt(request.slotEndsAt()).withOccurredAt(now));
            case RELEASE_QUOTA -> new Outgoing("player", "ReleaseQuota.v1", new ReleaseQuotaV1()
                    .withBookingId(request.bookingId()).withSagaType(request.sagaType()).withOccurredAt(now));
            case CHARGE_SHARES -> new Outgoing("payment", "ChargeShares.v1", new ChargeSharesV1()
                    .withBookingId(request.bookingId()).withSagaType(request.sagaType())
                    .withShares(request.shares().stream()
                            .map(s -> new Share().withPlayerId(s.playerId()).withAmountCents(s.amountCents())).toList())
                    .withOccurredAt(now));
            case REFUND_BOOKING -> new Outgoing("payment", "RefundBooking.v1", new RefundBookingV1()
                    .withBookingId(request.bookingId()).withSagaType(request.sagaType()).withReason(reason)
                    .withOccurredAt(now));
            case CONFIRM_BOOKING -> new Outgoing("booking", "ConfirmBooking.v1", new ConfirmBookingV1()
                    .withBookingId(request.bookingId()).withSagaType(request.sagaType()).withOccurredAt(now));
            case FAIL_BOOKING -> new Outgoing("booking", "FailBooking.v1", new FailBookingV1()
                    .withBookingId(request.bookingId()).withSagaType(request.sagaType()).withReason(reason)
                    .withOccurredAt(now));
        };
    }

    private void send(MutinyEmitter<String> emitter, String type, AsyncSagaRequest request, Object command) {
        String id = UUID.nameUUIDFromBytes((request.sagaType() + ":" + request.bookingId() + ":" + type)
                .getBytes(StandardCharsets.UTF_8)).toString();
        RecordHeaders headers = new RecordHeaders();
        headers.add("id", id.getBytes(StandardCharsets.UTF_8));
        headers.add("eventType", type.getBytes(StandardCharsets.UTF_8));
        try {
            emitter.sendMessageAndAwait(Message.of(json.writeValueAsString(command))
                    .addMetadata(OutgoingKafkaRecordMetadata.<String>builder()
                            .withKey(request.bookingId().toString()).withHeaders(headers).build()));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not write " + type, e);
        }
    }
}
