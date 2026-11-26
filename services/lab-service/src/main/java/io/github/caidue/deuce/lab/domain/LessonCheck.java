package io.github.caidue.deuce.lab.domain;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;

/** The invariants of a lesson run (ADR 0018, ADR 0019), checked against the services and the reported steps. */
public final class LessonCheck {

    private LessonCheck() {}

    /** SETTLED: the player paid the price, and the payouts add up to it. FAILED: nobody paid, nobody was paid out. */
    public static InvariantCheck moneyAddsUp(String outcome, long priceCents, long capturedCents, long paidOutCents) {
        return moneyAddsUp(outcome, priceCents, capturedCents, paidOutCents, 0);
    }

    /** As above; a late cancellation (ADR 0022) leaves the court fee charged and paid out to the club. */
    public static InvariantCheck moneyAddsUp(String outcome, long priceCents, long capturedCents, long paidOutCents,
                                             long feeCents) {
        if ("REFUNDED".equals(outcome) && feeCents > 0) {
            return new InvariantCheck("the club keeps its court fee, the rest went back",
                    capturedCents == feeCents && paidOutCents == feeCents,
                    "still charged %d, still paid out %d, fee %d".formatted(capturedCents, paidOutCents, feeCents));
        }
        if ("SETTLED".equals(outcome)) {
            return new InvariantCheck("the payouts add up to the charge",
                    capturedCents == priceCents && paidOutCents == capturedCents,
                    "charged %d, paid out %d, price %d".formatted(capturedCents, paidOutCents, priceCents));
        }
        if ("REFUNDED".equals(outcome)) {
            return new InvariantCheck("everyone got their money back", capturedCents == 0 && paidOutCents == 0,
                    "still charged %d, still paid out %d".formatted(capturedCents, paidOutCents));
        }
        return new InvariantCheck("nobody paid and nobody was paid out", capturedCents == 0 && paidOutCents == 0,
                "charged %d, paid out %d".formatted(capturedCents, paidOutCents));
    }

    /**
     * After the pivot (the charge) the saga only goes forward: no compensation may follow it, until the player cancels.
     * A cancellation is a new saga with a pivot of its own (ADR 0021), so its undo steps do not count.
     */
    public static InvariantCheck nothingUndoneAfterThePivot(List<SagaStep> steps) {
        List<SagaStep> ordered = steps.stream().sorted(Comparator.comparing(SagaStep::occurredAt))
                .takeWhile(step -> !step.cancelsTheLesson()).toList();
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

    /** The cancellation's order (ADR 0021): the player is refunded before the coach gives the payout back. */
    public static InvariantCheck playerRefundedFirst(List<SagaStep> steps, String coachPayee) {
        var refund = steps.stream().filter(s -> "REFUND_LESSON".equals(s.step())).findFirst();
        var coach = steps.stream().filter(s -> "REVERSE_PAYOUT".equals(s.step()) && coachPayee.equals(s.playerId()))
                .findFirst();
        boolean holds = refund.isPresent() && coach.isPresent() && !refund.get().occurredAt().isAfter(coach.get().occurredAt());
        return new InvariantCheck("the player is refunded before the coach pays back", holds,
                refund.isEmpty() || coach.isEmpty() ? "a step is missing" : "refunded %d ms before the coach paid back"
                        .formatted(Duration.between(refund.get().occurredAt(), coach.get().occurredAt()).toMillis()));
    }

    /** A late cancellation takes back only the coach's payout: the club keeps its court fee (ADR 0022). */
    public static InvariantCheck onlyTheCoachGivesBack(List<SagaStep> steps, String coachPayee) {
        List<String> payees = steps.stream().filter(s -> "REVERSE_PAYOUT".equals(s.step())).map(SagaStep::playerId).toList();
        return new InvariantCheck("only the coach gives the payout back", payees.equals(List.of(coachPayee)),
                "taken back from " + payees);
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
