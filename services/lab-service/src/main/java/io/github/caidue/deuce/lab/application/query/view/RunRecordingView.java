package io.github.caidue.deuce.lab.application.query.view;

import java.util.List;

/**
 * A run with every step of its saga, and for a tournament run every entry list it showed: what the UI replays (the
 * replay file format). {@code boards} is empty for other runs.
 */
public record RunRecordingView(int version, RunView run, List<StepView> steps, List<BoardView> boards) {}
