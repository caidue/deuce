package io.github.caidue.deuce.coaching.application.saga;

import io.github.caidue.deuce.coaching.domain.PayoutDue;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** What the lesson saga needs; Temporal records it as the workflow's input. */
public record LessonRequest(UUID lessonId, String playerId, String courtId, Instant startsAt, long priceCents,
                            List<PayoutDue> payouts) {}
