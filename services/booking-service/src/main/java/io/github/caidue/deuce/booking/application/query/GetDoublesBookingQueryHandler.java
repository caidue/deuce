package io.github.caidue.deuce.booking.application.query;

import io.github.caidue.deuce.booking.application.query.port.BookingReadModel;
import io.github.caidue.deuce.booking.application.query.view.DoublesBookingView;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

@ApplicationScoped
public class GetDoublesBookingQueryHandler {

    private final BookingReadModel readModel;

    GetDoublesBookingQueryHandler(BookingReadModel readModel) {
        this.readModel = readModel;
    }

    public Optional<DoublesBookingView> handle(GetDoublesBookingQuery query) {
        return readModel.doublesBooking(query.bookingId());
    }
}
