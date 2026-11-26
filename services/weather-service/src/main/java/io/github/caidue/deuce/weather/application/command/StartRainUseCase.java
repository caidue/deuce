package io.github.caidue.deuce.weather.application.command;

import io.github.caidue.deuce.weather.application.command.port.RainSpells;
import io.github.caidue.deuce.weather.application.command.port.WeatherEventPublisher;
import io.github.caidue.deuce.weather.domain.RainSpell;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.util.UUID;

/** The simulated weather turns: rain over the club for a while, announced as RainStarted (ADR 0013). */
@ApplicationScoped
public class StartRainUseCase {

    private final RainSpells spells;
    private final WeatherEventPublisher events;
    private final Clock clock;

    StartRainUseCase(RainSpells spells, WeatherEventPublisher events, Clock clock) {
        this.spells = spells;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public RainSpell handle(StartRainCommand command) {
        RainSpell.Forecast forecast = RainSpell.forecast(UUID.randomUUID(), command.startsAt(), command.endsAt(),
                clock.instant());
        spells.add(forecast.spell());
        events.publish(forecast.event());
        return forecast.spell();
    }
}
