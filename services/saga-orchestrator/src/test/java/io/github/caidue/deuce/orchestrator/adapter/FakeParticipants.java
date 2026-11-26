package io.github.caidue.deuce.orchestrator.adapter;

import io.github.caidue.deuce.orchestrator.application.command.port.BookingParticipant;
import io.github.caidue.deuce.orchestrator.application.command.port.PaymentParticipant;
import io.github.caidue.deuce.orchestrator.application.command.port.PlayerParticipant;
import io.github.caidue.deuce.orchestrator.application.saga.Hold;
import io.github.caidue.deuce.orchestrator.application.saga.SagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.ShareDue;
import io.github.caidue.deuce.orchestrator.application.saga.StepResult;
import io.quarkus.test.Mock;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/** All three participants in memory, recording calls per booking. The system tests use the real services. */
@Mock
@ApplicationScoped
public class FakeParticipants implements BookingParticipant, PlayerParticipant, PaymentParticipant {

    static final Map<UUID, List<String>> CALLS = new ConcurrentHashMap<>();
    static final Set<String> DECLINED_PLAYERS = ConcurrentHashMap.newKeySet();
    /** The next quota reservation fails like an unreachable service once; Temporal must retry it. */
    static final AtomicBoolean FAIL_NEXT_QUOTA_CALL = new AtomicBoolean();

    static List<String> calls(UUID booking) {
        return CALLS.getOrDefault(booking, List.of());
    }

    private static void record(UUID booking, String call) {
        CALLS.computeIfAbsent(booking, b -> new CopyOnWriteArrayList<>()).add(call);
    }

    @Override
    public Hold hold(SagaRequest request, String sagaType) {
        record(request.bookingId(), "hold " + sagaType);
        return Hold.held(request.startsAt().plusSeconds(3600), request.playerIds().stream().map(p -> new ShareDue(p, 600)).toList());
    }

    @Override
    public StepResult confirm(UUID bookingId) {
        record(bookingId, "confirm");
        return StepResult.ok();
    }

    @Override
    public void fail(UUID bookingId, String reason) {
        record(bookingId, "fail " + reason);
    }

    @Override
    public StepResult reserveQuota(UUID bookingId, List<String> playerIds, Instant slotEndsAt, String sagaType) {
        if (FAIL_NEXT_QUOTA_CALL.compareAndSet(true, false)) {
            record(bookingId, "reserve quota: connection refused");
            throw new IllegalStateException("player-service unreachable");
        }
        record(bookingId, "reserve quota");
        return StepResult.ok();
    }

    @Override
    public void releaseQuota(UUID bookingId) {
        record(bookingId, "release quota");
    }

    @Override
    public StepResult charge(UUID bookingId, ShareDue share, String idempotencyKey) {
        record(bookingId, "charge " + idempotencyKey);
        return DECLINED_PLAYERS.contains(share.playerId())
                ? StepResult.rejected("PAYMENT_DECLINED")
                : StepResult.ok();
    }

    @Override
    public void refundAll(UUID bookingId) {
        record(bookingId, "refund");
    }
}
