package io.github.caidue.deuce.coaching.application.command;

public record RegisterCoachCommand(String coachId, String name, long lessonPriceCents, long courtFeeCents) {}
