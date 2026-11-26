package io.github.caidue.deuce.lab.adapter.out.config;

import io.github.caidue.deuce.lab.application.command.RunTimings;
import jakarta.inject.Singleton;
import jakarta.enterprise.inject.Produces;
import java.time.Clock;
import java.time.Duration;
import org.eclipse.microprofile.config.inject.ConfigProperty;

class LabConfiguration {

    @Produces
    @Singleton
    RunTimings runTimings(@ConfigProperty(name = "deuce.lab.saga-timeout") Duration sagaTimeout,
                          @ConfigProperty(name = "deuce.lab.settle-timeout") Duration settleTimeout,
                          @ConfigProperty(name = "deuce.lab.poll-interval") Duration pollInterval,
                          @ConfigProperty(name = "deuce.lab.telemetry-quiet") Duration telemetryQuiet,
                          @ConfigProperty(name = "deuce.lab.rain-timeout") Duration rainTimeout) {
        return new RunTimings(sagaTimeout, settleTimeout, pollInterval, telemetryQuiet, rainTimeout);
    }

    @Produces
    @Singleton
    Clock clock() {
        return Clock.systemUTC();
    }
}
