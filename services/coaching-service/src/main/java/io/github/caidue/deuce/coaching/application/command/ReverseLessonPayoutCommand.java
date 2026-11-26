package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.domain.PayoutDue;
import java.util.UUID;

public record ReverseLessonPayoutCommand(UUID lessonId, PayoutDue payout) {}
