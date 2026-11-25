package io.github.caidue.deuce.booking.application.query;

import io.github.caidue.deuce.booking.application.query.port.BookingReadModel;
import io.github.caidue.deuce.booking.application.query.view.CourtAvailabilityView;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

@ApplicationScoped
public class GetCourtAvailabilityQueryHandler {

    private final BookingReadModel readModel;

    GetCourtAvailabilityQueryHandler(BookingReadModel readModel) {
        this.readModel = readModel;
    }

    public Optional<CourtAvailabilityView> handle(GetCourtAvailabilityQuery query) {
        return readModel.availability(query.courtId(), query.date());
    }
}
