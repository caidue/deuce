package io.github.caidue.deuce.payment.application.command;

import java.util.UUID;

public record RefundBookingCommand(UUID bookingId) {}
