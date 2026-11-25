package io.github.caidue.deuce.lib.testsupport.fixtures.good.application.query.port;

import io.github.caidue.deuce.lib.testsupport.fixtures.good.application.query.view.BookingView;
import java.util.Optional;

public interface BookingReadModel {
    Optional<BookingView> find(String bookingId);
}
