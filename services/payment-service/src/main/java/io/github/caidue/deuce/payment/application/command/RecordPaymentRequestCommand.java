package io.github.caidue.deuce.payment.application.command;

import io.github.caidue.deuce.payment.domain.Share;
import java.util.List;
import java.util.UUID;

public record RecordPaymentRequestCommand(UUID bookingId, String sagaType, List<Share> shares) {}
