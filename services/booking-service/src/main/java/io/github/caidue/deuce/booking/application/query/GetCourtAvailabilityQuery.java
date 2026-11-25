package io.github.caidue.deuce.booking.application.query;

import java.time.LocalDate;

/** The bookable slots of one court on one day (the club's local date). */
public record GetCourtAvailabilityQuery(String courtId, LocalDate date) {}
