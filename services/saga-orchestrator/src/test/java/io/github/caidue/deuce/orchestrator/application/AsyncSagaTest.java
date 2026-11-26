package io.github.caidue.deuce.orchestrator.application;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.caidue.deuce.orchestrator.application.saga.AsyncSaga;
import io.github.caidue.deuce.orchestrator.application.saga.AsyncSagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.AsyncSteps;
import io.github.caidue.deuce.orchestrator.application.saga.ParticipantCommand;
import io.github.caidue.deuce.orchestrator.application.saga.Reply;
import io.github.caidue.deuce.orchestrator.application.saga.SagaOutcome;
import io.github.caidue.deuce.orchestrator.application.saga.ShareDue;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AsyncSagaTest {

    private static final List<String> PLAYERS = List.of("ana", "ben", "carla", "dan");

    /** Answers commands from a script; a missing answer is a timeout. */
    static final class ScriptedParticipants implements AsyncSteps {
        final List<String> sent = new ArrayList<>();
        final Map<String, Reply> answers = new HashMap<>();

        ScriptedParticipants answer(String type, String reason) {
            answers.put(type, new Reply(type, reason));
            return this;
        }

        @Override
        public void send(ParticipantCommand command, String reason) {
            sent.add(reason == null ? command.name() : command + " " + reason);
        }

        @Override
        public Optional<Reply> await(Set<String> types, Duration timeout) {
            return types.stream().filter(answers::containsKey).findFirst().map(answers::get);
        }
    }

    private static SagaOutcome run(String sagaType, ScriptedParticipants participants) {
        AsyncSagaRequest request = new AsyncSagaRequest(UUID.randomUUID(), sagaType, PLAYERS,
                Instant.parse("2026-12-24T10:00:00Z"), PLAYERS.stream().map(p -> new ShareDue(p, 600)).toList());
        return new AsyncSaga(participants, Duration.ofSeconds(1)).run(request);
    }

    @Test
    void fantasyFictionGoesStepByStep() {
        var participants = new ScriptedParticipants().answer("QuotaReserved", null).answer("PaymentsCompleted", null)
                .answer("DoublesBookingConfirmed", null);

        assertThat(run("fantasy-fiction", participants).status()).isEqualTo("CONFIRMED");
        assertThat(participants.sent).containsExactly("RESERVE_QUOTA", "CHARGE_SHARES", "CONFIRM_BOOKING");
    }

    @Test
    void fantasyFictionChargesNobodyWhenTheQuotaIsRefused() {
        var participants = new ScriptedParticipants().answer("QuotaRejected", "NO_MEMBERSHIP")
                .answer("DoublesBookingFailed", "QUOTA_REJECTED");

        assertThat(run("fantasy-fiction", participants).failureReason()).isEqualTo("QUOTA_REJECTED");
        assertThat(participants.sent).containsExactly("RESERVE_QUOTA", "FAIL_BOOKING QUOTA_REJECTED");
    }

    @Test
    void aDeclinedPaymentReleasesTheQuota() {
        var participants = new ScriptedParticipants().answer("QuotaReserved", null)
                .answer("PaymentsFailed", "PAYMENT_DECLINED").answer("DoublesBookingFailed", "PAYMENT_DECLINED");

        assertThat(run("fantasy-fiction", participants).failureReason()).isEqualTo("PAYMENT_DECLINED");
        assertThat(participants.sent).containsExactly("RESERVE_QUOTA", "CHARGE_SHARES",
                "RELEASE_QUOTA PAYMENT_DECLINED", "FAIL_BOOKING PAYMENT_DECLINED");
    }

    @Test
    void parallelChargesWhileTheQuotaIsCheckedAndRefundsWhenItIsRefused() {
        var participants = new ScriptedParticipants().answer("QuotaRejected", "NO_MEMBERSHIP")
                .answer("PaymentsCompleted", null).answer("DoublesBookingFailed", "QUOTA_REJECTED");

        assertThat(run("parallel", participants).failureReason()).isEqualTo("QUOTA_REJECTED");
        assertThat(participants.sent).containsExactly("RESERVE_QUOTA", "CHARGE_SHARES",
                "REFUND_BOOKING QUOTA_REJECTED", "FAIL_BOOKING QUOTA_REJECTED");
    }

    @Test
    void aSilentParticipantIsTreatedLikeARefusal() {
        var participants = new ScriptedParticipants().answer("QuotaReserved", null);

        assertThat(run("fantasy-fiction", participants).failureReason()).isEqualTo("TIMED_OUT");
        assertThat(participants.sent).containsExactly("RESERVE_QUOTA", "CHARGE_SHARES",
                "REFUND_BOOKING TIMED_OUT", "RELEASE_QUOTA TIMED_OUT", "FAIL_BOOKING TIMED_OUT");
    }

    @Test
    void anExpiredHoldUndoesEverything() {
        var participants = new ScriptedParticipants().answer("QuotaReserved", null).answer("PaymentsCompleted", null)
                .answer("DoublesBookingFailed", "HOLD_EXPIRED");

        assertThat(run("parallel", participants).failureReason()).isEqualTo("HOLD_EXPIRED");
        assertThat(participants.sent).endsWith("CONFIRM_BOOKING", "REFUND_BOOKING HOLD_EXPIRED",
                "RELEASE_QUOTA HOLD_EXPIRED", "FAIL_BOOKING HOLD_EXPIRED");
    }
}
