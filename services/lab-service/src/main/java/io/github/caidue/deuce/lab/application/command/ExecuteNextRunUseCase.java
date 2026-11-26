package io.github.caidue.deuce.lab.application.command;

import io.github.caidue.deuce.lab.application.command.port.BookingDesk;
import io.github.caidue.deuce.lab.application.command.port.BookingDesk.Attempt;
import io.github.caidue.deuce.lab.application.command.port.BookingDesk.Booking;
import io.github.caidue.deuce.lab.application.command.port.ClubGate;
import io.github.caidue.deuce.lab.application.command.port.LiveUpdates;
import io.github.caidue.deuce.lab.application.command.port.NetworkFaults;
import io.github.caidue.deuce.lab.application.command.port.PaymentDesk;
import io.github.caidue.deuce.lab.application.command.port.PlayerRegistry;
import io.github.caidue.deuce.lab.application.command.port.RunRepository;
import io.github.caidue.deuce.lab.application.command.port.SagaStepRepository;
import io.github.caidue.deuce.lab.application.command.port.Weather;
import io.github.caidue.deuce.lab.domain.AnswerCheck;
import io.github.caidue.deuce.lab.domain.Fault;
import io.github.caidue.deuce.lab.domain.FaultWindow;
import io.github.caidue.deuce.lab.domain.InvariantCheck;
import io.github.caidue.deuce.lab.domain.Run;
import io.github.caidue.deuce.lab.domain.Rush;
import io.github.caidue.deuce.lab.domain.RunMetrics;
import io.github.caidue.deuce.lab.domain.SagaStep;
import io.github.caidue.deuce.lab.domain.ServiceStates;
import jakarta.enterprise.context.ApplicationScoped;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.jboss.logging.Logger;

/**
 * Plays the oldest queued run against the real services. Lesson and tournament runs are played by {@link LessonRun}
 * and {@link TournamentRun} (ADR 0019); a doubles run the same way for every saga variant:
 *
 * <ol>
 *   <li>register four fresh players with the scenario's memberships, set the provider's and the network's faults;</li>
 *   <li>book a free slot with the run's saga type and wait for the booking's final status;</li>
 *   <li>RAIN only: make it rain on the confirmed booking and wait until booking-service moved it indoors or
 *       cancelled it (ADR 0013). Another booking, made just before on another outdoor court, is first in line for
 *       the indoor court, so the run's booking is the one that waits and is cancelled;</li>
 *   <li>RUSH_HOUR instead books through the gateway (ADR 0014): twelve groups rush one Sunday 10:00 slot at once,
 *       each trying the courts in turn until it gets one or gives up; the run follows the first winner's saga and
 *       also checks that every court went to one group and every winner was confirmed;</li>
 *   <li>wait until all invariants hold (or the settle timeout passes) and measure the run from the saga steps.</li>
 * </ol>
 *
 * Not transactional: it waits on other services for seconds. Each save is its own transaction.
 */
@ApplicationScoped
public class ExecuteNextRunUseCase {

    private static final Logger LOG = Logger.getLogger(ExecuteNextRunUseCase.class);
    private static final ZoneId CLUB = ZoneId.of("Europe/Berlin");
    private static final List<String> COURTS = List.of("clay-1", "clay-2", "indoor-1", "padel-1");
    private static final List<String> OUTDOOR_COURTS = List.of("clay-1", "clay-2", "padel-1");
    private static final int PLAYERS = 4;
    private static final int SLOT_ATTEMPTS = 5;

    private final RunRepository runs;
    private final SagaStepRepository steps;
    private final PlayerRegistry players;
    private final BookingDesk bookings;
    private final PaymentDesk payments;
    private final NetworkFaults network;
    private final Weather weather;
    private final ClubGate gate;
    private final LiveUpdates live;
    private final RunTimings timings;
    private final LessonRun lessons;
    private final TournamentRun tournaments;
    private final Clock clock;

    ExecuteNextRunUseCase(RunRepository runs, SagaStepRepository steps, PlayerRegistry players, BookingDesk bookings,
                          PaymentDesk payments, NetworkFaults network, Weather weather, ClubGate gate,
                          LiveUpdates live, RunTimings timings, LessonRun lessons, TournamentRun tournaments,
                          Clock clock) {
        this.runs = runs;
        this.steps = steps;
        this.players = players;
        this.bookings = bookings;
        this.payments = payments;
        this.network = network;
        this.weather = weather;
        this.gate = gate;
        this.live = live;
        this.timings = timings;
        this.lessons = lessons;
        this.tournaments = tournaments;
        this.clock = clock;
    }

    /** Returns the id of the run it played, if any was queued. */
    public Optional<UUID> handle(ExecuteNextRunCommand command) {
        Optional<Run> next = runs.nextQueued();
        next.ifPresent(run -> {
            switch (run.scenario().kind()) {
                case DOUBLES -> play(run);
                case LESSON -> lessons.play(run);
                case TOURNAMENT -> tournaments.play(run);
            }
        });
        return next.map(Run::id);
    }

    private void play(Run run) {
        List<String> playerIds = List.of();
        FaultTimer faultTimer = new FaultTimer();
        try {
            playerIds = players.registerFresh(run.id(), run.scenario().memberships());
            payments.setFaults(run.scenario().declined(playerIds), run.scenario().providerDelayMillis());
            run.scenario().fault().filter(Fault::onTheNetwork).ifPresent(fault -> {
                faultTimer.started(fault, clock.instant());
                network.apply(fault, () -> {
                    faultTimer.ended(clock.instant());
                    live.fault(fault, false);
                });
                live.fault(fault, true);
            });

            Rush rush = null;
            Booked booked;
            if (run.scenario().rushGroups() > 0) {
                Map<String, List<String>> groups = registerGroups(run, playerIds);
                rush = rushTheClub(run, groups);
                Rush.Attempt first = rush.firstWinner()
                        .orElseThrow(() -> new IllegalStateException("Nobody got a court in the rush"));
                playerIds = groups.get(first.player());
                booked = new Booked(first.bookingId(), first.sentAt());
            } else {
                booked = run.scenario().rains() ? bookBesideANeighbour(run, playerIds) : bookFreeSlot(run, playerIds);
            }
            run.start(booked.bookingId(), booked.requestedAt());
            runs.save(run);
            live.run(run, playerIds);

            Booking outcome = await("the booking's final status", timings.sagaTimeout(),
                    () -> bookings.booking(booked.bookingId()).filter(b -> !b.pending()));
            String sagaAnswer = outcome.status();
            if (run.scenario().rains()) {
                outcome = rainOn(outcome, run.scenario().fault().orElseThrow(), faultTimer);
            }
            Instant finalSeen = clock.instant();
            clearFaults(run);   // compensations should not be slowed down by the scenario
            faultTimer.ended(clock.instant());

            List<InvariantCheck> checks = settle(outcome);
            Instant settled = clock.instant();
            List<SagaStep> sagaSteps = awaitFinalStep(booked.bookingId());
            checks = new ArrayList<>(checks);
            checks.add(AnswerCheck.of(sagaAnswer, sagaSteps));
            if (checks.stream().allMatch(InvariantCheck::holds)) {
                checks = settleAgain(outcome, checks);   // late work may have changed the services' state too
            }
            if (rush != null) {
                checks.add(rush.oneGroupPerCourt(COURTS));
                checks.add(everyWinnerConfirmed(rush));
            }
            run.finish(outcome.status(), outcome.failureReason(), checks,
                    RunMetrics.of(booked.requestedAt(), finalSeen, settled, sagaSteps), clock.instant());
        } catch (RuntimeException e) {
            LOG.warnf(e, "Run %s aborted", run.id());
            run.abort(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(), clock.instant());
        } finally {
            clearFaults(run);
            faultTimer.ended(clock.instant());
        }
        faultTimer.window().ifPresent(run::recordFault);
        runs.save(run);
        live.run(run, playerIds);
    }

    private record Booked(UUID bookingId, Instant requestedAt) {}

    /** The fault's start, and its end: when Toxiproxy restored a cut link, or when the lab cleared the faults. */
    private static final class FaultTimer {
        private Fault fault;
        private Instant startedAt;
        private final AtomicReference<Instant> endedAt = new AtomicReference<>();

        void started(Fault active, Instant at) {
            fault = active;
            startedAt = at;
        }

        void ended(Instant at) {
            endedAt.compareAndSet(null, at);
        }

        Optional<FaultWindow> window() {
            return fault == null ? Optional.empty() : Optional.of(new FaultWindow(fault, startedAt, endedAt.get()));
        }
    }

    /** Picks a random future slot; tries another one if it is taken (no saga starts then). */
    private Booked bookFreeSlot(Run run, List<String> playerIds) {
        String lastRejection = null;
        for (int attempt = 0; attempt < SLOT_ATTEMPTS; attempt++) {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            String court = COURTS.get(random.nextInt(COURTS.size()));
            Instant startsAt = randomStart(14, 400);
            Instant requestedAt = clock.instant();
            Attempt booked = bookings.book(run.sagaType(), court, startsAt, playerIds);
            if (booked.bookingId().isPresent()) {
                return new Booked(booked.bookingId().get(), requestedAt);
            }
            lastRejection = booked.rejection();
        }
        throw new IllegalStateException("No slot could be held: " + lastRejection);
    }

    /** RUSH_HOUR: the run's own players are the first group; the others are registered like them. */
    private Map<String, List<String>> registerGroups(Run run, List<String> firstGroup) {
        Map<String, List<String>> groups = new LinkedHashMap<>();
        groups.put(firstGroup.getFirst(), firstGroup);
        for (int g = 1; g < run.scenario().rushGroups(); g++) {
            List<String> group = players.registerFresh(
                    UUID.nameUUIDFromBytes(("rush-" + g + "-" + run.id()).getBytes(StandardCharsets.UTF_8)),
                    run.scenario().memberships());
            groups.put(group.getFirst(), group);
        }
        return groups;
    }

    /**
     * Every group clicks at the same moment. A group tries the courts one after the other, twice round, until a hold
     * works; the gateway counts each attempt against its first player, so a group that keeps losing is turned back.
     */
    private Rush rushTheClub(Run run, Map<String, List<String>> groups) {
        Instant sunday = LocalDate.now(clock.withZone(CLUB)).plusWeeks(ThreadLocalRandom.current().nextInt(150, 400))
                .with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).atTime(LocalTime.of(10, 0)).atZone(CLUB)
                .toInstant();
        List<Rush.Attempt> attempts = new CopyOnWriteArrayList<>();
        CountDownLatch go = new CountDownLatch(1);
        List<List<String>> all = List.copyOf(groups.values());
        try (ExecutorService rush = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> clicks = new ArrayList<>();
            for (int g = 0; g < all.size(); g++) {
                List<String> group = all.get(g);
                int firstCourt = g % COURTS.size();
                clicks.add(rush.submit(() -> {
                    go.await();
                    for (int attempt = 0; attempt < 2 * COURTS.size(); attempt++) {
                        String court = COURTS.get((firstCourt + attempt) % COURTS.size());
                        Instant sentAt = clock.instant();
                        ClubGate.Answer answer = gate.attempt(run.sagaType(), court, sunday, group);
                        attempts.add(new Rush.Attempt(group.getFirst(), court, answer.status(),
                                answer.bookingId().orElse(null), sentAt, clock.instant()));
                        live.gate(group.getFirst(), court, answer.status());
                        if (answer.won()) {
                            return null;
                        }
                    }
                    return null;
                }));
            }
            go.countDown();
            for (Future<?> click : clicks) {
                click.get();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("A group could not reach the gate: " + e.getCause().getMessage(), e);
        }
        return new Rush(attempts);
    }

    /** Every group that got a court ends with a confirmed booking. */
    private InvariantCheck everyWinnerConfirmed(Rush rush) {
        List<String> statuses = rush.winners().stream()
                .map(w -> await("a winner's final status", timings.sagaTimeout(),
                        () -> bookings.booking(w.bookingId()).filter(b -> !b.pending())).status())
                .toList();
        long confirmed = statuses.stream().filter("CONFIRMED"::equals).count();
        return new InvariantCheck("every winner is confirmed", confirmed == statuses.size(),
                "%d of %d winners confirmed".formatted(confirmed, statuses.size()));
    }

    /**
     * RAIN: four other players book another outdoor court at the same time first (with the same saga type), so
     * they are first in line for the indoor court when it rains. Then the run's players book.
     */
    private Booked bookBesideANeighbour(Run run, List<String> playerIds) {
        List<String> neighbours = players.registerFresh(
                UUID.nameUUIDFromBytes(("neighbours-" + run.id()).getBytes(StandardCharsets.UTF_8)),
                run.scenario().memberships());
        String lastRejection = null;
        for (int attempt = 0; attempt < SLOT_ATTEMPTS; attempt++) {
            List<String> courts = new ArrayList<>(OUTDOOR_COURTS);
            Collections.shuffle(courts);
            // Rain stays in booking-service for good: keep it away from the days other runs and tests book.
            Instant startsAt = randomStart(450, 900);
            Attempt neighbour = bookings.book(run.sagaType(), courts.get(0), startsAt, neighbours);
            if (neighbour.bookingId().isEmpty()) {
                lastRejection = neighbour.rejection();
                continue;
            }
            Booking neighbourOutcome = await("the neighbours' booking", timings.sagaTimeout(),
                    () -> bookings.booking(neighbour.bookingId().get()).filter(b -> !b.pending()));
            if (!"CONFIRMED".equals(neighbourOutcome.status())) {
                throw new IllegalStateException("The neighbours' booking was not confirmed: " + neighbourOutcome.failureReason());
            }
            Instant requestedAt = clock.instant();
            Attempt booked = bookings.book(run.sagaType(), courts.get(1), startsAt, playerIds);
            if (booked.bookingId().isPresent()) {
                return new Booked(booked.bookingId().get(), requestedAt);
            }
            lastRejection = booked.rejection();
        }
        throw new IllegalStateException("No slot could be held: " + lastRejection);
    }

    /**
     * Rains on the confirmed booking (half the fault's time before its start, half after) and waits until booking-service
     * moved it indoors or cancelled it. Returns the booking as it is then.
     */
    private Booking rainOn(Booking confirmed, Fault rain, FaultTimer faultTimer) {
        if (!"CONFIRMED".equals(confirmed.status())) {
            throw new IllegalStateException("Rain needs a confirmed booking, the saga answered " + confirmed.status());
        }
        Duration half = Duration.ofMillis(rain.millis() / 2);
        faultTimer.started(rain, clock.instant());
        live.fault(rain, true);
        weather.rain(confirmed.startsAt().minus(half), confirmed.startsAt().plus(half));
        return await("the booking after the rain", timings.rainTimeout(), () -> bookings.booking(confirmed.id())
                .filter(b -> "CANCELLED".equals(b.status())
                        || "CONFIRMED".equals(b.status()) && !b.courtId().equals(confirmed.courtId())));
    }

    private Instant randomStart(int fromDay, int untilDay) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        return LocalDate.now(clock.withZone(CLUB)).plusDays(random.nextInt(fromDay, untilDay))
                .atTime(LocalTime.of(random.nextInt(9, 20), 0)).atZone(CLUB).toInstant();
    }

    /** Asks every service until the invariants hold; after the settle timeout the failed checks are the result. */
    private List<InvariantCheck> settle(Booking outcome) {
        Instant deadline = clock.instant().plus(timings.settleTimeout());
        LocalDate clubDate = outcome.startsAt().atZone(CLUB).toLocalDate();
        while (true) {
            ServiceStates states = new ServiceStates(outcome.status(), payments.charges(outcome.id()),
                    players.quotaReserved(outcome.id()), bookings.slotStatus(outcome.courtId(), clubDate, outcome.startsAt()));
            List<InvariantCheck> checks = states.invariants(PLAYERS);
            if (checks.stream().allMatch(InvariantCheck::holds) || clock.instant().isAfter(deadline)) {
                return checks;
            }
            pause();
        }
    }

    /**
     * Waits for booking-service's final step and then until no new step arrived for the quiet period (at most 10 s).
     * Telemetry travels through Kafka, and work still in flight is invisible to the invariant checks: a Horror Story
     * looked clean at its outcome, then the bank committed two more charges (and refunds) 1.5 s later.
     */
    private List<SagaStep> awaitFinalStep(UUID sagaId) {
        Instant deadline = clock.instant().plus(Duration.ofSeconds(10));
        List<SagaStep> sagaSteps = steps.forSaga(sagaId);
        int seen = -1;
        Instant quietSince = clock.instant();
        while (clock.instant().isBefore(deadline)) {
            boolean ended = sagaSteps.stream().anyMatch(SagaStep::endsTheBooking);
            if (sagaSteps.size() != seen) {
                seen = sagaSteps.size();
                quietSince = clock.instant();
            } else if (ended && !clock.instant().isBefore(quietSince.plus(timings.telemetryQuiet()))) {
                break;
            }
            pause();
            sagaSteps = steps.forSaga(sagaId);
        }
        return sagaSteps;
    }

    private List<InvariantCheck> settleAgain(Booking outcome, List<InvariantCheck> checks) {
        List<InvariantCheck> again = new ArrayList<>(settle(outcome));
        again.add(checks.getLast());
        return again;
    }

    private <T> T await(String what, Duration timeout, Supplier<Optional<T>> probe) {
        Instant deadline = clock.instant().plus(timeout);
        while (clock.instant().isBefore(deadline)) {
            Optional<T> value = probe.get();
            if (value.isPresent()) {
                return value.get();
            }
            pause();
        }
        throw new IllegalStateException("Gave up waiting for " + what + " after " + timeout);
    }

    private void clearFaults(Run run) {
        try {
            payments.setFaults(List.of(), 0);
        } catch (RuntimeException e) {
            LOG.warnf("Could not clear the payment provider's faults: %s", e.getMessage());
        }
        run.scenario().fault().ifPresent(fault -> {
            try {
                if (fault.onTheNetwork()) {
                    network.clear();
                }
                if (fault.kind() != Fault.Kind.CUT) {
                    live.fault(fault, false);   // the rain stops for the lab once the booking settled
                }
            } catch (RuntimeException e) {
                LOG.warnf("Could not clear the network faults: %s", e.getMessage());
            }
        });
    }

    private void pause() {
        try {
            Thread.sleep(timings.pollInterval());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted", e);
        }
    }
}
