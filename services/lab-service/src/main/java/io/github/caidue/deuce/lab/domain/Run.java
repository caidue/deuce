package io.github.caidue.deuce.lab.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * One lab run: a scenario played through one saga variant.
 *
 * <pre>
 * QUEUED ── start(booking) ──▶ RUNNING ── finish(outcome, invariants, metrics) ──▶ FINISHED
 *    └──────────────── abort(error) ───────────┴──────────────────────────────────▶ ABORTED
 * </pre>
 */
public final class Run {

    public enum Status {
        QUEUED,
        RUNNING,
        FINISHED,
        ABORTED
    }

    private final UUID id;
    private final Scenario scenario;
    private final String sagaType;
    private final Instant requestedAt;
    private Status status;
    private UUID bookingId;
    private Instant startedAt;
    private String outcome;
    private String failureReason;
    private List<InvariantCheck> invariants;
    private RunMetrics metrics;
    private String error;
    private Instant finishedAt;
    private FaultWindow faultWindow;

    private Run(UUID id, Scenario scenario, String sagaType, Instant requestedAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.scenario = Objects.requireNonNull(scenario, "scenario");
        this.sagaType = Objects.requireNonNull(sagaType, "sagaType");
        this.requestedAt = Objects.requireNonNull(requestedAt, "requestedAt");
        this.status = Status.QUEUED;
        this.invariants = List.of();
    }

    /** The saga variants the lab can run (ADR 0010, ADR 0012). */
    public static final List<String> SAGA_TYPES = List.of("epic", "phone-tag", "fairy-tale", "time-travel", "fantasy-fiction",
            "horror-story", "parallel", "anthology");

    public static Run queue(UUID id, Scenario scenario, String sagaType, Instant now) {
        if (scenario.fixedSagaType().isPresent()) {
            return new Run(id, scenario, scenario.fixedSagaType().get(), now);   // lessons and tournaments
        }
        if (!SAGA_TYPES.contains(sagaType)) {
            throw new IllegalArgumentException("Unknown saga type " + sagaType + ", expected one of " + SAGA_TYPES);
        }
        return new Run(id, scenario, sagaType, now);
    }

    /** Rebuilds a run from storage. */
    public static Run restore(UUID id, Scenario scenario, String sagaType, Instant requestedAt, Status status,
                              UUID bookingId, Instant startedAt, String outcome, String failureReason,
                              List<InvariantCheck> invariants, RunMetrics metrics, String error, Instant finishedAt,
                              FaultWindow faultWindow) {
        Run run = new Run(id, scenario, sagaType, requestedAt);
        run.status = status;
        run.bookingId = bookingId;
        run.startedAt = startedAt;
        run.outcome = outcome;
        run.failureReason = failureReason;
        run.invariants = List.copyOf(invariants);
        run.metrics = metrics;
        run.error = error;
        run.finishedAt = finishedAt;
        run.faultWindow = faultWindow;
        return run;
    }

    /** The booking was requested at {@code requestedBookingAt}; the saga named by the booking id is running. */
    public void start(UUID booking, Instant requestedBookingAt) {
        requireStatus(Status.QUEUED);
        bookingId = Objects.requireNonNull(booking, "booking");
        startedAt = Objects.requireNonNull(requestedBookingAt, "requestedBookingAt");
        status = Status.RUNNING;
    }

    public void finish(String bookingOutcome, String reason, List<InvariantCheck> checks, RunMetrics measured,
                       Instant now) {
        requireStatus(Status.RUNNING);
        outcome = Objects.requireNonNull(bookingOutcome, "bookingOutcome");
        failureReason = reason;
        invariants = List.copyOf(checks);
        metrics = Objects.requireNonNull(measured, "measured");
        finishedAt = now;
        status = Status.FINISHED;
    }

    /** The run could not be completed, e.g. a service was down. Nothing is concluded about the saga. */
    public void abort(String why, Instant now) {
        if (status == Status.FINISHED || status == Status.ABORTED) {
            return;
        }
        error = why;
        finishedAt = now;
        status = Status.ABORTED;
    }

    /** Records when the scenario's network fault was active. */
    public void recordFault(FaultWindow window) {
        if (scenario.fault().filter(window.fault()::equals).isEmpty()) {
            throw new IllegalArgumentException("Run %s has no fault %s".formatted(id, window.fault()));
        }
        faultWindow = window;
    }

    public boolean invariantsHold() {
        return invariants.stream().allMatch(InvariantCheck::holds);
    }

    private void requireStatus(Status expected) {
        if (status != expected) {
            throw new IllegalStateException("Run %s is %s, not %s".formatted(id, status, expected));
        }
    }

    public UUID id() {
        return id;
    }

    public Scenario scenario() {
        return scenario;
    }

    public String sagaType() {
        return sagaType;
    }

    public Instant requestedAt() {
        return requestedAt;
    }

    public Status status() {
        return status;
    }

    public UUID bookingId() {
        return bookingId;
    }

    public Instant startedAt() {
        return startedAt;
    }

    public String outcome() {
        return outcome;
    }

    public String failureReason() {
        return failureReason;
    }

    public List<InvariantCheck> invariants() {
        return invariants;
    }

    public RunMetrics metrics() {
        return metrics;
    }

    public String error() {
        return error;
    }

    public Instant finishedAt() {
        return finishedAt;
    }

    /** The network fault's active time, or null without one. */
    public FaultWindow faultWindow() {
        return faultWindow;
    }
}
