package io.github.caidue.deuce.lib.testsupport.fixtures.good.application.query;

import io.github.caidue.deuce.lib.testsupport.fixtures.good.application.query.port.BookingReadModel;
import io.github.caidue.deuce.lib.testsupport.fixtures.good.application.query.view.BookingView;
import java.util.Optional;

public class GetBookingQueryHandler {
    private final BookingReadModel readModel;

    public GetBookingQueryHandler(BookingReadModel readModel) {
        this.readModel = readModel;
    }

    public Optional<BookingView> handle(GetBookingQuery query) {
        return readModel.find(query.bookingId());
    }
}
