package io.github.caidue.deuce.booking.adapter.in.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public record DoublesBookingRequest(@NotBlank String courtId, @NotNull Instant startsAt,
                                    @NotNull @Size(min = 4, max = 4) List<@NotBlank String> playerIds) {}
