package io.github.caidue.deuce.lab.domain;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;

/** The invariants of a lesson run (ADR 0018, ADR 0019), checked against the services and the reported steps. */
public final class LessonCheck {

    private LessonCheck() {}

    /** SETTLED: the player paid the price, and the payouts add up to it. FAILED: nobody paid, nobody was paid out. */
    public static InvariantCheck moneyAddsUp(String outcome, long priceCents, long capturedCents, long paidOutCents) {
        if ("SETTLED".equals(outcome)) {
            return new InvariantCheck("the payouts add up to the charge",
                    capturedCents == priceCents && paidOutCents == capturedCents,
                    "charged %d, paid out %d, price %d".formatted(capturedCents, paidOutCents, priceCents));
        }
        return new InvariantCheck("nobody paid and nobody was paid out", capturedCents == 0 && paidOutCents == 0,
                "charged %d, paid out %d".formatted(capturedCents, paidOutCents));
    }

    /** After the pivot (the charge) the saga only goes forward: no compensation may follow it. */
    public static InvariantCheck nothingUndoneAfterThePivot(List<SagaStep> steps) {
        List<SagaStep> ordered = steps.stream().sorted(Comparator.comparing(SagaStep::occurredAt)).toList();
        int pivot = -1;
        for (int i = 0; i < ordered.size(); i++) {
            if (ordered.get(i).passesThePivot()) {
                pivot = i;
                break;
            }
        }
        if (pivot < 0) {
            return new InvariantCheck("nothing is undone after the pivot", true, "the saga never passed the pivot");
        }
        List<String> undone = ordered.subList(pivot + 1, ordered.size()).stream().filter(SagaStep::compensation)
                .map(SagaStep::step).toList();
        return new InvariantCheck("nothing is undone after the pivot", undone.isEmpty(),
                undone.isEmpty() ? "only forward steps after the charge" : "undone after the charge: " + undone);
    }

    /** SETTLED: the court is booked for the lesson. FAILED: it is free again. */
    public static InvariantCheck courtMatches(String outcome, String slotStatus) {
        String expected = "SETTLED".equals(outcome) ? "BOOKED" : "FREE";
        return new InvariantCheck("the court matches the lesson", expected.equals(slotStatus),
                "court is " + slotStatus + ", lesson " + outcome);
    }

    /** An unreachable coach must not hold up the club: the club's payout comes first. */
    public static InvariantCheck clubNotHeldUp(List<SagaStep> steps, String coachPayee) {
        var club = steps.stream().filter(s -> "PAY_OUT".equals(s.step()) && "club".equals(s.playerId())).findFirst();
        var coach = steps.stream().filter(s -> "PAY_OUT".equals(s.step()) && coachPayee.equals(s.playerId())).findFirst();
        boolean holds = club.isPresent() && coach.isPresent() && !club.get().occurredAt().isAfter(coach.get().occurredAt());
        return new InvariantCheck("the club is not held up by the coach", holds, club.isEmpty() || coach.isEmpty()
                ? "a payout is missing" : "club paid %d ms before the coach".formatted(
                        Duration.between(club.get().occurredAt(), coach.get().occurredAt()).toMillis()));
    }
}
