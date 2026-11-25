package io.github.caidue.deuce.payment.application.command;

import java.util.UUID;

public record RecordQuotaReservedCommand(UUID bookingId, String sagaType) {}
