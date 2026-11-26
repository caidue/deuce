package io.github.caidue.deuce.lab.application.command;

import io.github.caidue.deuce.lab.application.command.port.BookingDesk;
import io.github.caidue.deuce.lab.application.command.port.CoachingDesk;
import io.github.caidue.deuce.lab.application.command.port.CoachingDesk.Lesson;
import io.github.caidue.deuce.lab.application.command.port.LiveUpdates;
import io.github.caidue.deuce.lab.application.command.port.PaymentDesk;
import io.github.caidue.deuce.lab.application.command.port.PlayerRegistry;
import io.github.caidue.deuce.lab.application.command.port.RunRepository;
import io.github.caidue.deuce.lab.domain.Fault;
import io.github.caidue.deuce.lab.domain.FaultWindow;
import io.github.caidue.deuce.lab.domain.InvariantCheck;
import io.github.caidue.deuce.lab.domain.LessonCheck;
import io.github.caidue.deuce.lab.domain.Run;
import io.github.caidue.deuce.lab.domain.RunMetrics;
import io.github.caidue.deuce.lab.domain.SagaStep;
import io.github.caidue.deuce.lab.domain.Scenario;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import org.jboss.logging.Logger;

/**
 * Plays a lesson run (ADR 0018, ADR 0019): one fresh member books a lesson with the coach, the payment provider
 * declines them or cannot reach the coach for a while, and the run follows the lesson saga from the steps
 * coaching-service reports until it is SETTLED or FAILED. Then it checks the money, the court and the pivot.
 */
@ApplicationScoped
public class LessonRun {

    private static final Logger LOG = Logger.getLogger(LessonRun.class);
    private static final ZoneId CLUB = ZoneId.of("Europe/Berlin");
    private static final List<String> COURTS = List.of("clay-1", "clay-2", "indoor-1", "padel-1");
    private static final int SLOT_ATTEMPTS = 5;
    /** Temporal tries a payout again after at most 30 s (ADR 0018). */
    private static final Duration RETRY_SLACK = Duration.ofSeconds(45);

    private final RunRepository runs;
    private final PlayerRegistry players;
    private final CoachingDesk coaching;
    private final PaymentDesk payments;
    private final BookingDesk bookings;
    private final LiveUpdates live;
    private final Polling polling;
    private final RunTimings timings;
    private final Clock clock;

    LessonRun(RunRepository runs, PlayerRegistry players, CoachingDesk coaching, PaymentDesk payments,
              BookingDesk bookings, LiveUpdates live, Polling polling, RunTimings timings, Clock clock) {
        this.runs = runs;
        this.players = players;
        this.coaching = coaching;
        this.payments = payments;
        this.bookings = bookings;
        this.live = live;
        this.polling = polling;
        this.timings = timings;
        this.clock = clock;
    }

    public void play(Run run) {
        List<String> playerIds = List.of();
        Optional<Fault> fault = run.scenario().fault();
        Instant faultStarted = null;
        Instant faultEnded = null;
        try {
            playerIds = players.registerFresh(run.id(), run.scenario().memberships());
            String player = playerIds.getFirst();
            boolean cancels = run.scenario().cancelsTheLesson();
            payments.setFaults(run.scenario().declined(playerIds), 0,
                    fault.filter(f -> !cancels).map(f -> List.of(f.link())).orElse(List.of()));
            if (fault.isPresent() && !cancels) {
                faultStarted = clock.instant();
                live.fault(fault.get(), true);
            }

            Booked booked = book(player, run.scenario().booksSoon());
            run.start(booked.lesson().id(), booked.requestedAt());
            runs.save(run);
            live.run(run, playerIds);

            if (fault.isPresent() && !cancels) {
                // The payee stays unreachable for the fault's time after the lesson was booked.
                polling.pause(Duration.ofMillis(fault.get().millis()));
                payments.setFaults(List.of(), 0, List.of());
                faultEnded = clock.instant();
                live.fault(fault.get(), false);
            }
            Lesson lesson = polling.await("the lesson to settle or fail", timings.sagaTimeout().plus(RETRY_SLACK),
                    () -> coaching.lesson(booked.lesson().id()).filter(Lesson::finished));
            if (cancels) {
                if (fault.isPresent()) {
                    payments.setFaults(List.of(), 0, List.of(fault.get().link()));
                    faultStarted = clock.instant();
                    live.fault(fault.get(), true);
                    endFaultLater(fault.get());
                }
                coaching.cancel(lesson.id());
                lesson = polling.await("the cancelled lesson's money to go back", timings.sagaTimeout().plus(RETRY_SLACK),
                        () -> coaching.lesson(booked.lesson().id()).filter(Lesson::refunded));
                faultEnded = faultStarted == null ? null : faultCleared;
            }
            Instant finalSeen = clock.instant();
            List<SagaStep> sagaSteps = polling.finalSteps(lesson.id(),
                    cancels ? SagaStep::closesTheLesson : SagaStep::endsTheLesson);
            List<InvariantCheck> checks = settle(run, lesson, booked, sagaSteps);
            run.finish(lesson.status(), lesson.failureReason(), checks,
                    RunMetrics.of(booked.requestedAt(), finalSeen, clock.instant(), sagaSteps), clock.instant());
        } catch (RuntimeException e) {
            LOG.warnf(e, "Run %s aborted", run.id());
            run.abort(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(), clock.instant());
        } finally {
            clearFaults();
            if (fault.isPresent() && faultStarted != null) {
                live.fault(fault.get(), false);
                run.recordFault(new FaultWindow(fault.get(), faultStarted, faultEnded == null ? clock.instant() : faultEnded));
            }
        }
        runs.save(run);
        live.run(run, playerIds);
    }

    private record Booked(Lesson lesson, String courtId, Instant startsAt, Instant requestedAt) {}

    /** When the cancellation's fault was cleared; set by the thread that clears it. */
    private volatile Instant faultCleared;

    /** The cancellation call waits while the payee is unreachable, so another thread ends the fault on time. */
    private void endFaultLater(Fault fault) {
        faultCleared = null;
        Thread.ofVirtual().start(() -> {
            polling.pause(Duration.ofMillis(fault.millis()));
            payments.setFaults(List.of(), 0, List.of());
            faultCleared = clock.instant();
            live.fault(fault, false);
        });
    }

    /** Picks a random future hour; tries another one if the coach or the court is taken then. */
    private Booked book(String player, boolean booksSoon) {
        String last = null;
        for (int attempt = 0; attempt < SLOT_ATTEMPTS; attempt++) {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            String court = COURTS.get(random.nextInt(COURTS.size()));
            // Lessons stay away from the days the doubles runs and the system tests book; a late cancellation needs one
            // within the next 24 hours.
            Instant startsAt = booksSoon ? soonHour(random)
                    : LocalDate.now(clock.withZone(CLUB)).plusDays(random.nextInt(950, 1040))
                            .atTime(LocalTime.of(random.nextInt(9, 20), 0)).atZone(CLUB).toInstant();
            Instant requestedAt = clock.instant();
            Optional<Lesson> lesson = coaching.book(Scenario.Lesson.COACH, player, court, startsAt);
            if (lesson.isEmpty()) {
                last = "COACH_BOOKED";
                continue;
            }
            String reason = lesson.get().failureReason();
            if ("FAILED".equals(lesson.get().status()) && reason != null && reason.startsWith("SLOT_")) {
                last = reason;   // someone else has the court: not what the scenario is about
                continue;
            }
            return new Booked(lesson.get(), court, startsAt, requestedAt);
        }
        throw new IllegalStateException("No hour for a lesson could be booked: " + last);
    }

    /** A full hour between 2 and 23 hours from now, during the day: a cancellation then is late (ADR 0022). */
    private Instant soonHour(ThreadLocalRandom random) {
        Instant first = clock.instant().plus(Duration.ofHours(2)).truncatedTo(ChronoUnit.HOURS)
                .plus(Duration.ofHours(1));
        List<Instant> hours = new ArrayList<>();
        for (Instant hour = first; hour.isBefore(clock.instant().plus(Duration.ofHours(23))); hour = hour.plus(Duration.ofHours(1))) {
            int clubHour = hour.atZone(CLUB).getHour();
            if (clubHour >= 9 && clubHour < 20) {
                hours.add(hour);
            }
        }
        return hours.get(random.nextInt(hours.size()));
    }

    /** Asks the services until the lesson's invariants hold; after the settle timeout the failed checks are the result. */
    private List<InvariantCheck> settle(Run run, Lesson lesson, Booked booked, List<SagaStep> sagaSteps) {
        Instant deadline = clock.instant().plus(timings.settleTimeout());
        LocalDate clubDate = booked.startsAt().atZone(CLUB).toLocalDate();
        while (true) {
            long captured = lesson.bookingId() == null ? 0 : payments.capturedCents(lesson.bookingId());
            List<InvariantCheck> checks = new ArrayList<>(List.of(
                    LessonCheck.moneyAddsUp(lesson.status(), lesson.priceCents(), captured, payments.paidOutCents(lesson.id()),
                            lesson.cancellationFeeCents()),
                    LessonCheck.courtMatches(lesson.status(), bookings.slotStatus(booked.courtId(), clubDate, booked.startsAt())),
                    LessonCheck.nothingUndoneAfterThePivot(sagaSteps)));
            if (run.scenario().booksSoon()) {
                checks.add(LessonCheck.onlyTheCoachGivesBack(sagaSteps, Scenario.Lesson.COACH_PAYEE));
            } else if (run.scenario().cancelsTheLesson()) {
                checks.add(LessonCheck.playerRefundedFirst(sagaSteps, Scenario.Lesson.COACH_PAYEE));
            } else if (run.scenario().fault().isPresent()) {
                checks.add(LessonCheck.clubNotHeldUp(sagaSteps, Scenario.Lesson.COACH_PAYEE));
            }
            if (checks.stream().allMatch(InvariantCheck::holds) || clock.instant().isAfter(deadline)) {
                return checks;
            }
            polling.pause(timings.pollInterval());
        }
    }

    private void clearFaults() {
        try {
            payments.setFaults(List.of(), 0, List.of());
        } catch (RuntimeException e) {
            LOG.warnf("Could not clear the payment provider's faults: %s", e.getMessage());
        }
    }
}
