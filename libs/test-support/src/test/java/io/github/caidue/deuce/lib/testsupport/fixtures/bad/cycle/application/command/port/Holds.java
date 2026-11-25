package io.github.caidue.deuce.lib.testsupport.fixtures.bad.cycle.application.command.port;

import io.github.caidue.deuce.lib.testsupport.fixtures.bad.cycle.application.command.HoldId;

public interface Holds {
    void release(HoldId id);
}
