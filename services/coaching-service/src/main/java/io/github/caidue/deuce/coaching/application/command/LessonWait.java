package io.github.caidue.deuce.coaching.application.command;

import java.time.Duration;

/** How long POST /lessons waits for the saga to pass the pivot or fail (deuce.coaching.lesson-wait). */
public record LessonWait(Duration duration) {}
