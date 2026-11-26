package io.github.caidue.deuce.coaching.adapter.out.time;

import io.github.caidue.deuce.coaching.application.command.LessonWait;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import java.time.Clock;
import java.time.Duration;
import org.eclipse.microprofile.config.inject.ConfigProperty;

class ClockProducer {

    @Produces
    @Singleton
    Clock clock() {
        return Clock.systemUTC();
    }

    @Produces
    @Singleton
    LessonWait lessonWait(@ConfigProperty(name = "deuce.coaching.lesson-wait") Duration wait) {
        return new LessonWait(wait);
    }
}
