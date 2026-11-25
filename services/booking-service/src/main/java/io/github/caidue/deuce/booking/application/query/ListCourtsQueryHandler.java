package io.github.caidue.deuce.booking.application.query;

import io.github.caidue.deuce.booking.application.query.port.BookingReadModel;
import io.github.caidue.deuce.booking.application.query.view.CourtView;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class ListCourtsQueryHandler {

    private final BookingReadModel readModel;

    ListCourtsQueryHandler(BookingReadModel readModel) {
        this.readModel = readModel;
    }

    public List<CourtView> handle(ListCourtsQuery query) {
        return readModel.courts();
    }
}
