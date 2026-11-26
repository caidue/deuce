package io.github.caidue.deuce.weather.application.query;

import io.github.caidue.deuce.weather.application.query.port.WeatherReadModel;
import io.github.caidue.deuce.weather.application.query.view.RainView;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class ListRainQueryHandler {

    private final WeatherReadModel readModel;

    ListRainQueryHandler(WeatherReadModel readModel) {
        this.readModel = readModel;
    }

    public List<RainView> handle(ListRainQuery query) {
        return readModel.rain();
    }
}
