package io.github.caidue.deuce.lib.testsupport.fixtures.bad.usecasewithtwomethods.application.command;

public class HoldCourtUseCase {
    public void handle(HoldCourtCommand command) {}

    public void release(String courtId) {}
}
