package io.github.caidue.deuce.lab.application.query.port;

import io.github.caidue.deuce.lab.application.query.view.ComparisonRow;
import io.github.caidue.deuce.lab.application.query.view.BoardView;
import io.github.caidue.deuce.lab.application.query.view.RunView;
import io.github.caidue.deuce.lab.application.query.view.StepView;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LabReadModel {

    /** The latest runs, newest first. */
    List<RunView> runs(int limit);

    Optional<RunView> run(UUID runId);

    List<StepView> steps(UUID sagaId);

    /** The entry lists a tournament run showed, in order (ADR 0020). */
    List<BoardView> boards(UUID runId);

    /** Finished runs aggregated per saga type and scenario. */
    List<ComparisonRow> comparison();
}
