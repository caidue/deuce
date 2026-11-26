package io.github.caidue.deuce.lab.application.query.view;

import java.util.List;

/** A run with every step of its saga: what the UI replays (the replay file format). */
public record RunRecordingView(int version, RunView run, List<StepView> steps) {}
