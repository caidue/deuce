package io.github.caidue.deuce.orchestrator.application.saga;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A doubles booking to run as a saga. The booking id is chosen by booking-service and names the saga. */
public record SagaRequest(UUID bookingId, String courtId, Instant startsAt, List<String> playerIds) {}
