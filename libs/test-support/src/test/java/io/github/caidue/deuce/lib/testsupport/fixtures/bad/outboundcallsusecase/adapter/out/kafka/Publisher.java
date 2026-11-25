package io.github.caidue.deuce.lib.testsupport.fixtures.bad.outboundcallsusecase.adapter.out.kafka;

import io.github.caidue.deuce.lib.testsupport.fixtures.bad.outboundcallsusecase.application.command.NotifyCommand;
import io.github.caidue.deuce.lib.testsupport.fixtures.bad.outboundcallsusecase.application.command.NotifyUseCase;

public class Publisher {
    void publish() {
        new NotifyUseCase().handle(new NotifyCommand());
    }
}
