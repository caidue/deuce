package io.github.caidue.deuce.booking.application.query.view;

import java.time.LocalDate;
import java.util.List;

public record CourtAvailabilityView(String courtId, LocalDate date, List<SlotView> slots) {}
