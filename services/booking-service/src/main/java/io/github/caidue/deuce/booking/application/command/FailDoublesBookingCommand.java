package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.domain.BookingId;

public record FailDoublesBookingCommand(BookingId booking, String reason) {}
