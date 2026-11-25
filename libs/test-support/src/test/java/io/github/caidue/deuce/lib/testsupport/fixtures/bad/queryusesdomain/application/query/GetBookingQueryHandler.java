package io.github.caidue.deuce.lib.testsupport.fixtures.bad.queryusesdomain.application.query;

import io.github.caidue.deuce.lib.testsupport.fixtures.bad.queryusesdomain.domain.Booking;

public class GetBookingQueryHandler {
    public Booking handle(GetBookingQuery query) {
        return new Booking(query.id());
    }
}
