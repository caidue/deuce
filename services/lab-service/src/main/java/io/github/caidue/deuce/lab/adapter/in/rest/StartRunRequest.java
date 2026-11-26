package io.github.caidue.deuce.lab.adapter.in.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** scenario: EVERYONE_PAYS, PAYMENT_DECLINED, NO_MEMBERSHIP or SLOW_PAYMENT; sagaType: epic or anthology. */
public record StartRunRequest(@NotNull String scenario, @NotBlank String sagaType) {}
