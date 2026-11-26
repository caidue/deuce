package io.github.caidue.deuce.lab.adapter.out.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lab.application.command.port.RunRepository;
import io.github.caidue.deuce.lab.domain.FaultWindow;
import io.github.caidue.deuce.lab.domain.InvariantCheck;
import io.github.caidue.deuce.lab.domain.NetworkFault;
import io.github.caidue.deuce.lab.domain.Run;
import io.github.caidue.deuce.lab.domain.RunMetrics;
import io.github.caidue.deuce.lab.domain.Scenario;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
class JpaRunRepository implements RunRepository {

    private static final TypeReference<List<InvariantCheck>> CHECKS = new TypeReference<>() {};

    private final EntityManager entityManager;
    private final ObjectMapper json;

    JpaRunRepository(EntityManager entityManager, ObjectMapper json) {
        this.entityManager = entityManager;
        this.json = json;
    }

    @Override
    @Transactional
    public void save(Run run) {
        RunEntity entity = entityManager.find(RunEntity.class, run.id());
        boolean isNew = entity == null;
        if (isNew) {
            entity = new RunEntity();
            entity.id = run.id();
        }
        entity.scenario = run.scenario().name();
        entity.sagaType = run.sagaType();
        entity.status = run.status().name();
        entity.requestedAt = run.requestedAt();
        entity.bookingId = run.bookingId();
        entity.startedAt = run.startedAt();
        entity.outcome = run.outcome();
        entity.failureReason = run.failureReason();
        entity.invariants = write(run.invariants());
        RunMetrics metrics = run.metrics();
        if (metrics != null) {
            entity.latencyMs = metrics.latencyMillis();
            entity.inconsistencyMs = metrics.inconsistencyWindowMillis();
            entity.settledMs = metrics.settledAfterMillis();
            entity.steps = metrics.steps();
            entity.compensations = metrics.compensations();
            entity.services = metrics.services();
        }
        entity.error = run.error() == null ? null : run.error().substring(0, Math.min(1000, run.error().length()));
        entity.finishedAt = run.finishedAt();
        FaultWindow window = run.faultWindow();
        if (window != null) {
            entity.faultKind = window.fault().kind().name();
            entity.faultLink = window.fault().link();
            entity.faultMillis = window.fault().millis();
            entity.faultStartedAt = window.startedAt();
            entity.faultEndedAt = window.endedAt();
        }
        if (isNew) {
            entityManager.persist(entity);   // all fields set first: the insert captures them now
        }
    }

    @Override
    @Transactional
    public Optional<Run> nextQueued() {
        return entityManager.createQuery(
                        "select r from RunEntity r where r.status = 'QUEUED' order by r.requestedAt", RunEntity.class)
                .setMaxResults(1)
                .getResultStream().findFirst().map(this::toRun);
    }

    private Run toRun(RunEntity e) {
        RunMetrics metrics = e.latencyMs == null ? null : new RunMetrics(e.latencyMs, e.inconsistencyMs, e.settledMs,
                e.steps, e.compensations, e.services);
        return Run.restore(e.id, Scenario.valueOf(e.scenario), e.sagaType, e.requestedAt, Run.Status.valueOf(e.status),
                e.bookingId, e.startedAt, e.outcome, e.failureReason, read(e.invariants), metrics, e.error,
                e.finishedAt, e.faultKind == null ? null : new FaultWindow(new NetworkFault(
                        NetworkFault.Kind.valueOf(e.faultKind), e.faultLink, e.faultMillis), e.faultStartedAt,
                        e.faultEndedAt));
    }

    private String write(List<InvariantCheck> checks) {
        try {
            return json.writeValueAsString(checks);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<InvariantCheck> read(String checks) {
        try {
            return json.readValue(checks, CHECKS);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
