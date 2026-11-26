package io.github.caidue.deuce.lab.adapter.in.rest;

import io.github.caidue.deuce.lab.application.command.StartRunCommand;
import io.github.caidue.deuce.lab.application.command.StartRunUseCase;
import io.github.caidue.deuce.lab.application.query.GetRunRecordingQuery;
import io.github.caidue.deuce.lab.application.query.GetRunRecordingQueryHandler;
import io.github.caidue.deuce.lab.application.query.ListRunsQuery;
import io.github.caidue.deuce.lab.application.query.ListRunsQueryHandler;
import io.github.caidue.deuce.lab.application.query.view.RunRecordingView;
import io.github.caidue.deuce.lab.application.query.view.RunView;
import io.github.caidue.deuce.lab.domain.Scenario;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jboss.resteasy.reactive.RestResponse;

/** Lab runs for the UI. A run is queued (202) and played by the run worker; follow it on /lab/stream. */
@Path("/lab/runs")
public class LabRunsResource {

    private final StartRunUseCase startRun;
    private final ListRunsQueryHandler listRuns;
    private final GetRunRecordingQueryHandler getRecording;

    LabRunsResource(StartRunUseCase startRun, ListRunsQueryHandler listRuns, GetRunRecordingQueryHandler getRecording) {
        this.startRun = startRun;
        this.listRuns = listRuns;
        this.getRecording = getRecording;
    }

    @POST
    public RestResponse<Map<String, UUID>> start(@Valid @NotNull StartRunRequest request) {
        UUID run = startRun.handle(new StartRunCommand(scenario(request.scenario()), request.sagaType()));
        return RestResponse.ResponseBuilder.accepted(Map.of("runId", run)).location(URI.create("/lab/runs/" + run)).build();
    }

    @GET
    public List<RunView> list(@QueryParam("limit") @DefaultValue("20") int limit) {
        return listRuns.handle(new ListRunsQuery(limit));
    }

    /** The run with all steps of its saga: the format the UI replays. */
    @GET
    @Path("/{id}")
    public RunRecordingView get(@PathParam("id") UUID id) {
        return getRecording.handle(new GetRunRecordingQuery(id)).orElseThrow(NotFoundException::new);
    }

    private static Scenario scenario(String name) {
        try {
            return Scenario.valueOf(name);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown scenario " + name + ", expected one of "
                    + List.of(Scenario.values()));
        }
    }
}
