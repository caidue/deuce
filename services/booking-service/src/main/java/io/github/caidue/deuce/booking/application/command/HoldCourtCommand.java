package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.domain.CourtId;
import io.github.caidue.deuce.booking.domain.PlayerId;
import java.time.Instant;

public record HoldCourtCommand(CourtId court, Instant startsAt, PlayerId player) {}
