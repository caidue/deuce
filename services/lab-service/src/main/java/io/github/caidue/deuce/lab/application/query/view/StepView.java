package io.github.caidue.deuce.lab.application.query.view;

import java.time.Instant;
import java.util.UUID;

public record StepView(UUID stepId, UUID sagaId, String sagaType, String service, String step, boolean compensation,
                       boolean rejected, String reason, String playerId, Long amountCents, Instant occurredAt) {}
