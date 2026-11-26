package io.github.caidue.deuce.booking.adapter.out.config;

import io.github.caidue.deuce.booking.application.command.WaitlistTimings;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import java.time.Duration;
import org.eclipse.microprofile.config.inject.ConfigProperty;

class WaitlistTimingsProducer {

    @Produces
    @Singleton
    WaitlistTimings waitlistTimings(@ConfigProperty(name = "deuce.booking.waitlist-wait") Duration wait) {
        return new WaitlistTimings(wait);
    }
}
