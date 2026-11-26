package io.github.caidue.deuce.weather.application.query.view;

import java.time.Instant;
import java.util.UUID;

public record RainView(UUID id, Instant startsAt, Instant endsAt) {}
