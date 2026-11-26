package io.github.caidue.deuce.lab.application.command;

import io.github.caidue.deuce.lab.domain.Scenario;

public record StartRunCommand(Scenario scenario, String sagaType) {}
