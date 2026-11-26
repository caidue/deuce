package io.github.caidue.deuce.lab.adapter.out.rest;

import io.github.caidue.deuce.lab.adapter.out.rest.weather.contract.api.RainApi;
import io.github.caidue.deuce.lab.adapter.out.rest.weather.contract.model.RainRequest;
import io.github.caidue.deuce.lab.application.command.port.Weather;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Instant;
import java.time.ZoneOffset;
import org.eclipse.microprofile.rest.client.inject.RestClient;

@ApplicationScoped
class RestWeather implements Weather {

    private final RainApi rain;

    RestWeather(@RestClient RainApi rain) {
        this.rain = rain;
    }

    @Override
    public void rain(Instant from, Instant until) {
        rain.startRain(new RainRequest().startsAt(from.atOffset(ZoneOffset.UTC)).endsAt(until.atOffset(ZoneOffset.UTC)));
    }
}
