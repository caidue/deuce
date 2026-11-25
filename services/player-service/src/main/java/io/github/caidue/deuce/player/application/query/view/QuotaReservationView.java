package io.github.caidue.deuce.player.application.query.view;

import java.util.List;
import java.util.UUID;

public record QuotaReservationView(UUID bookingId, List<String> playerIds, String status) {}
