package io.github.caidue.deuce.booking.application.query.view;

import java.time.LocalTime;

public record CourtView(String id, String name, String sport, String surface, boolean indoor,
                        LocalTime opensAt, LocalTime closesAt, String timeZone, long priceCents) {}
