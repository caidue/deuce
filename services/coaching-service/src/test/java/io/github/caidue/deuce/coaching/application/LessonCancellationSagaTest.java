package io.github.caidue.deuce.coaching.application;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.caidue.deuce.coaching.application.saga.CancellationRequest;
import io.github.caidue.deuce.coaching.application.saga.CancellationSteps;
import io.github.caidue.deuce.coaching.application.saga.LessonCancellationSaga;
import io.github.caidue.deuce.coaching.domain.PayoutDue;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LessonCancellationSagaTest {

    @Test
    void givesTheCourtBackRefundsThePlayerFirstThenTakesThePayoutsBack() {
        List<String> calls = new ArrayList<>();
        CancellationSteps steps = new CancellationSteps() {
            @Override
            public void cancelCourt(UUID lessonId, UUID bookingId, String reason) {
                calls.add("cancel court " + reason);
            }

            @Override
            public void refundPlayer(UUID lessonId, UUID bookingId, long refundCents) {
                calls.add("refund " + refundCents);
            }

            @Override
            public void reversePayouts(UUID lessonId, List<PayoutDue> payouts) {
                payouts.forEach(p -> calls.add("reverse " + p.payee()));
            }

            @Override
            public void close(UUID lessonId) {
                calls.add("close");
            }
        };

        var outcome = new LessonCancellationSaga(steps).run(new CancellationRequest(UUID.randomUUID(), UUID.randomUUID(),
                6000, List.of(new PayoutDue("coach:mila", 4500), new PayoutDue("club", 1500))));

        assertThat(outcome.status()).isEqualTo("REFUNDED");
        assertThat(calls).containsExactly("cancel court CANCELLED_BY_PLAYER", "refund 6000", "reverse coach:mila",
                "reverse club", "close");
    }
}
