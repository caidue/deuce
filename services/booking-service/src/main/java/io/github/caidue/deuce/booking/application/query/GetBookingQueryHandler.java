package io.github.caidue.deuce.booking.application.query;

import io.github.caidue.deuce.booking.application.query.port.BookingReadModel;
import io.github.caidue.deuce.booking.application.query.view.BookingView;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

@ApplicationScoped
public class GetBookingQueryHandler {

    private final BookingReadModel readModel;

    GetBookingQueryHandler(BookingReadModel readModel) {
        this.readModel = readModel;
    }

    public Optional<BookingView> handle(GetBookingQuery query) {
        return readModel.booking(query.bookingId());
    }
}
