package io.github.caidue.deuce.lab.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "lab_run")
class RunEntity {

    @Id
    UUID id;

    @Column(nullable = false)
    String scenario;

    @Column(name = "saga_type", nullable = false)
    String sagaType;

    @Column(nullable = false)
    String status;

    @Column(name = "requested_at", nullable = false)
    Instant requestedAt;

    @Column(name = "booking_id")
    UUID bookingId;

    @Column(name = "started_at")
    Instant startedAt;

    String outcome;

    @Column(name = "failure_reason")
    String failureReason;

    @Column(nullable = false)
    String invariants;

    @Column(name = "latency_ms")
    Long latencyMs;

    @Column(name = "inconsistency_ms")
    Long inconsistencyMs;

    @Column(name = "settled_ms")
    Long settledMs;

    Integer steps;

    Integer compensations;

    Integer services;

    String error;

    @Column(name = "finished_at")
    Instant finishedAt;

    @Column(name = "fault_kind")
    String faultKind;

    @Column(name = "fault_link")
    String faultLink;

    @Column(name = "fault_millis")
    Integer faultMillis;

    @Column(name = "fault_started_at")
    Instant faultStartedAt;

    @Column(name = "fault_ended_at")
    Instant faultEndedAt;
}
