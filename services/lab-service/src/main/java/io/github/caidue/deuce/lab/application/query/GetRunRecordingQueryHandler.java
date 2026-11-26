package io.github.caidue.deuce.lab.application.query;

import io.github.caidue.deuce.lab.application.query.port.LabReadModel;
import io.github.caidue.deuce.lab.application.query.view.RunRecordingView;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class GetRunRecordingQueryHandler {

    /** Version of the recording format, so a replay file says how to read it. */
    static final int FORMAT_VERSION = 1;

    private final LabReadModel readModel;

    GetRunRecordingQueryHandler(LabReadModel readModel) {
        this.readModel = readModel;
    }

    public Optional<RunRecordingView> handle(GetRunRecordingQuery query) {
        return readModel.run(query.runId()).map(run -> new RunRecordingView(FORMAT_VERSION, run,
                run.bookingId() == null ? List.of() : readModel.steps(run.bookingId()), readModel.boards(run.id())));
    }
}
