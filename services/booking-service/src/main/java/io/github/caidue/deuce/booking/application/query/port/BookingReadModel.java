package io.github.caidue.deuce.booking.application.query.port;

import io.github.caidue.deuce.booking.application.query.view.BookingView;
import io.github.caidue.deuce.booking.application.query.view.CourtAvailabilityView;
import io.github.caidue.deuce.booking.application.query.view.CourtView;
import io.github.caidue.deuce.booking.application.query.view.DoublesBookingView;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Read side: plain SQL on the same database as the write side (ADR 0007). */
public interface BookingReadModel {

    List<CourtView> courts();

    Optional<CourtAvailabilityView> availability(String courtId, LocalDate date);

    Optional<BookingView> booking(UUID id);

    Optional<DoublesBookingView> doublesBooking(UUID id);
}
