package io.github.caidue.deuce.lab.domain;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Whether the answer the booking gave stays true: after a booking failed, no player is charged and no other step
 * goes forward; after it was confirmed, nothing is undone. Compensations after a failure are fine, that is how a
 * failed saga cleans up. Found with the Horror Story (ADR 0012): it answered FAILED after its wait, and the bank
 * still charged two players afterwards (and refunded them a second later).
 *
 * <p>Rain (ADR 0013) changes a confirmed booking on purpose, so only the steps before the first RAIN_OUT judge the
 * saga's answer; the cancellation and refunds after it are the rain's, not the saga's.
 */
public final class AnswerCheck {

    public static final String NAME = "the client's answer stays true";

    private AnswerCheck() {}

    public static InvariantCheck of(String outcome, List<SagaStep> allSteps) {
        Optional<Instant> rain = allSteps.stream().filter(SagaStep::rainedOut).map(SagaStep::occurredAt)
                .min(Comparator.naturalOrder());
        List<SagaStep> steps = allSteps.stream()
                .filter(step -> rain.isEmpty() || step.occurredAt().isBefore(rain.get())).toList();
        Optional<SagaStep> end = steps.stream().filter(SagaStep::endsTheBooking)
                .min(Comparator.comparing(SagaStep::occurredAt));
        if (end.isEmpty()) {
            return new InvariantCheck(NAME, true, "no final step reported");
        }
        List<SagaStep> after = steps.stream().filter(step -> step.occurredAt().isAfter(end.get().occurredAt()))
                .filter(step -> "CONFIRMED".equals(outcome) ? step.compensation() : !step.compensation() && !step.rejected())
                .toList();
        if (after.isEmpty()) {
            return new InvariantCheck(NAME, true, "nothing contradicts " + outcome);
        }
        return new InvariantCheck(NAME, false, "%d step(s) after the booking %s: %s".formatted(after.size(),
                outcome.toLowerCase(), after.stream().map(SagaStep::step).distinct().toList()));
    }
}
