package io.github.caidue.deuce.lib.testsupport.fixtures.good.adapter.out.persistence;

import io.github.caidue.deuce.lib.testsupport.fixtures.good.application.command.port.BookingRepository;
import io.github.caidue.deuce.lib.testsupport.fixtures.good.application.query.view.BookingView;
import io.github.caidue.deuce.lib.testsupport.fixtures.good.application.query.port.BookingReadModel;
import io.github.caidue.deuce.lib.testsupport.fixtures.good.domain.Booking;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Implements a write port and a read port on the same store: CQRS on one database. */
public class InMemoryBookings implements BookingRepository, BookingReadModel {
    private final Map<String, Booking> rows = new HashMap<>();

    @Override
    public Booking get(String id) {
        return rows.computeIfAbsent(id, Booking::new);
    }

    @Override
    public void save(Booking booking) {
        rows.put(booking.id(), booking);
    }

    @Override
    public Optional<BookingView> find(String bookingId) {
        return Optional.ofNullable(rows.get(bookingId)).map(b -> new BookingView(b.id(), "HELD"));
    }
}
