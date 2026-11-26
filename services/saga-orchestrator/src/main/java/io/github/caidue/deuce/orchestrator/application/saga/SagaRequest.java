package io.github.caidue.deuce.orchestrator.application.saga;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A doubles booking to run as an orchestrated saga. The booking id is chosen by booking-service and names the saga;
 * the saga type (epic, fairy-tale) is passed on to the participants and the telemetry.
 */
public record SagaRequest(UUID bookingId, String sagaType, String courtId, Instant startsAt, List<String> playerIds) {}
