package io.github.caidue.deuce.lib.testsupport.fixtures.boundary.clean.booking;

import io.github.caidue.deuce.lib.testsupport.fixtures.boundary.clean.lib.inbox.Inbox;

public class Booking {
    private final Inbox inbox = new Inbox();

    public boolean first(String messageId) {
        return inbox.firstDelivery(messageId);
    }
}
