package io.github.caidue.deuce.coaching.adapter;

import io.github.caidue.deuce.coaching.application.command.port.CourtDesk;
import io.github.caidue.deuce.coaching.application.command.port.PaymentDesk;
import io.github.caidue.deuce.coaching.application.saga.CourtHold;
import io.github.caidue.deuce.coaching.application.saga.StepResult;
import io.quarkus.test.Mock;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** booking- and payment-service in memory, recording calls per player; the pacts pin the real APIs. */
@Mock
@ApplicationScoped
public class FakeParticipants implements CourtDesk, PaymentDesk {

    // Private, and changed through methods: a test reaches this bean through its client proxy, whose fields stay empty.
    private final Map<String, List<String>> calls = new ConcurrentHashMap<>();
    private final Set<String> takenCourts = ConcurrentHashMap.newKeySet();
    private final Set<String> expiringHolds = ConcurrentHashMap.newKeySet();
    private final Set<String> decliningPlayers = ConcurrentHashMap.newKeySet();
    private final Set<String> unreachablePayees = ConcurrentHashMap.newKeySet();
    private final Map<UUID, String> players = new ConcurrentHashMap<>();
    private final Map<String, String> paidOut = new ConcurrentHashMap<>();

    void takeCourt(String courtId, Instant startsAt) {
        takenCourts.add(courtId + "@" + startsAt);
    }

    void letHoldsRunOut(String playerId) {
        expiringHolds.add(playerId);
    }

    void decline(String playerId) {
        decliningPlayers.add(playerId);
    }

    void unreachable(String payee, boolean unreachable) {
        if (unreachable) {
            unreachablePayees.add(payee);
        } else {
            unreachablePayees.remove(payee);
        }
    }

    List<String> calls(String player) {
        return calls.getOrDefault(player, List.of());
    }

    private void record(String player, String call) {
        calls.computeIfAbsent(player, p -> new CopyOnWriteArrayList<>()).add(call);
    }

    @Override
    public CourtHold hold(UUID booking, String courtId, Instant startsAt, String playerId) {
        record(playerId, "hold " + courtId);
        if (takenCourts.contains(courtId + "@" + startsAt)) {
            return CourtHold.rejected("SLOT_BOOKED");
        }
        players.put(booking, playerId);
        return CourtHold.held(booking);
    }

    @Override
    public StepResult confirm(UUID bookingId) {
        String player = players.get(bookingId);
        record(player, "confirm");
        return expiringHolds.contains(player) ? StepResult.no("HOLD_EXPIRED") : StepResult.ok();
    }

    @Override
    public void cancel(UUID bookingId) {
        record(players.get(bookingId), "cancel");
    }

    @Override
    public StepResult charge(String idempotencyKey, UUID bookingId, String playerId, long amountCents) {
        record(playerId, "charge " + amountCents);
        return decliningPlayers.contains(playerId) ? StepResult.no("PAYMENT_DECLINED") : StepResult.ok();
    }

    @Override
    public void payOut(String idempotencyKey, UUID lessonId, String payee, long amountCents) {
        if (unreachablePayees.contains(payee)) {
            throw new IllegalStateException(payee + " unreachable");
        }
        if (paidOut.putIfAbsent(idempotencyKey, payee) == null) {
            record(lessonId.toString(), "pay " + payee + " " + amountCents);
        }
    }

    @Override
    public void refund(UUID bookingId, long amountCents) {
        record(players.get(bookingId), "refund " + amountCents);
    }

    @Override
    public void reversePayout(String idempotencyKey, UUID lessonId, String payee) {
        if (unreachablePayees.contains(payee)) {
            throw new IllegalStateException(payee + " unreachable");
        }
        if (paidOut.putIfAbsent(idempotencyKey, payee) == null) {
            record(lessonId.toString(), "reverse " + payee);
        }
    }
}
