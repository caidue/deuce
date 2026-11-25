package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.domain.CourtId;
import io.github.caidue.deuce.booking.domain.PlayerId;
import java.time.Instant;
import java.util.List;

public record BookDoublesAnthologyCommand(CourtId court, Instant startsAt, List<PlayerId> players) {}
