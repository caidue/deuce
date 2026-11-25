package io.github.caidue.deuce.lib.testsupport.fixtures.bad.contractoutsideadapter.application.command;

import io.github.caidue.deuce.lib.testsupport.fixtures.bad.contractoutsideadapter.adapter.in.messaging.contract.BookingHeld;

public record HoldCourtCommand(BookingHeld event) {}
