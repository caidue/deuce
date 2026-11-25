package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.domain.BookingId;

public record ConfirmDoublesBookingCommand(BookingId booking) {}
