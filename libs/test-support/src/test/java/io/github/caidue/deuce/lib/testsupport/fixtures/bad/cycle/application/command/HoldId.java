package io.github.caidue.deuce.lib.testsupport.fixtures.bad.cycle.application.command;

import io.github.caidue.deuce.lib.testsupport.fixtures.bad.cycle.application.command.port.Holds;

public record HoldId(String value, Holds holds) {}
