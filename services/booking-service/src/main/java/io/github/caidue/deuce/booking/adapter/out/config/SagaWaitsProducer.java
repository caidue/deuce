package io.github.caidue.deuce.booking.adapter.out.config;

import io.github.caidue.deuce.booking.application.command.SagaWaits;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import java.time.Duration;
import org.eclipse.microprofile.config.inject.ConfigProperty;

class SagaWaitsProducer {

    @Produces
    @Singleton
    SagaWaits sagaWaits(@ConfigProperty(name = "deuce.booking.horror-story-wait") Duration horrorStory,
                        @ConfigProperty(name = "deuce.booking.saga-poll") Duration poll) {
        return new SagaWaits(horrorStory, poll);
    }
}
