package io.github.caidue.deuce.weather.adapter.in.rest;

import io.github.caidue.deuce.weather.application.command.StartRainCommand;
import io.github.caidue.deuce.weather.application.command.StartRainUseCase;
import io.github.caidue.deuce.weather.application.query.ListRainQuery;
import io.github.caidue.deuce.weather.application.query.ListRainQueryHandler;
import io.github.caidue.deuce.weather.application.query.view.RainView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import java.util.List;
import org.jboss.resteasy.reactive.RestResponse;

/** The simulated weather (a lab control): make it rain over the club, and see the rain so far. */
@Path("/weather/rain")
public class WeatherResource {

    private final StartRainUseCase startRain;
    private final ListRainQueryHandler listRain;

    WeatherResource(StartRainUseCase startRain, ListRainQueryHandler listRain) {
        this.startRain = startRain;
        this.listRain = listRain;
    }

    @POST
    public RestResponse<RainView> start(@Valid @NotNull RainRequest request) {
        var spell = startRain.handle(new StartRainCommand(request.startsAt(), request.endsAt()));
        return RestResponse.ResponseBuilder.create(RestResponse.Status.CREATED,
                new RainView(spell.id(), spell.startsAt(), spell.endsAt())).build();
    }

    @GET
    public List<RainView> list() {
        return listRain.handle(new ListRainQuery());
    }
}
