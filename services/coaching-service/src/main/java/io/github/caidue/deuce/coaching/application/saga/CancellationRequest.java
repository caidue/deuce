package io.github.caidue.deuce.coaching.application.saga;

import io.github.caidue.deuce.coaching.domain.PayoutDue;
import java.util.List;
import java.util.UUID;

/** What the cancellation saga needs (ADR 0021); Temporal records it as the workflow's input. */
public record CancellationRequest(UUID lessonId, UUID bookingId, List<PayoutDue> payouts) {}
