package io.github.caidue.deuce.lib.testsupport.fixtures.bad.endpointviainterface.adapter.in.rest;

import io.github.caidue.deuce.lib.testsupport.fixtures.bad.endpointviainterface.adapter.in.rest.contract.BothApi;
import io.github.caidue.deuce.lib.testsupport.fixtures.bad.endpointviainterface.application.command.ACommand;
import io.github.caidue.deuce.lib.testsupport.fixtures.bad.endpointviainterface.application.command.AUseCase;
import io.github.caidue.deuce.lib.testsupport.fixtures.bad.endpointviainterface.application.command.BCommand;
import io.github.caidue.deuce.lib.testsupport.fixtures.bad.endpointviainterface.application.command.BUseCase;

/** Not annotated itself: the rule must find the endpoint through the interface. */
public class BothResource implements BothApi {
    private final AUseCase a = new AUseCase();
    private final BUseCase b = new BUseCase();

    @Override
    public void both() {
        a.handle(new ACommand());
        b.handle(new BCommand());
    }
}
