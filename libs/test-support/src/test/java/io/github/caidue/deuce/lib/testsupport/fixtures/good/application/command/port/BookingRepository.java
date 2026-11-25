package io.github.caidue.deuce.lib.testsupport.fixtures.good.application.command.port;

import io.github.caidue.deuce.lib.testsupport.fixtures.good.domain.Booking;

public interface BookingRepository {
    Booking get(String id);

    void save(Booking booking);
}
