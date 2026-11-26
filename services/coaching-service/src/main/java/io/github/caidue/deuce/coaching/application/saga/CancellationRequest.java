package io.github.caidue.deuce.coaching.application.saga;

import io.github.caidue.deuce.coaching.domain.PayoutDue;
import java.util.List;
import java.util.UUID;

/**
 * What the cancellation saga needs (ADR 0021, ADR 0022): how much the player gets back, and which payouts are taken
 * back; Temporal records it as the workflow's input.
 */
public record CancellationRequest(UUID lessonId, UUID bookingId, long refundCents, List<PayoutDue> payouts) {}
