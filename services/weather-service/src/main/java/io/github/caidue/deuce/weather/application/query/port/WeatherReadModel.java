package io.github.caidue.deuce.weather.application.query.port;

import io.github.caidue.deuce.weather.application.query.view.RainView;
import java.util.List;

public interface WeatherReadModel {

    /** The latest rain spells, newest first. */
    List<RainView> rain();
}
