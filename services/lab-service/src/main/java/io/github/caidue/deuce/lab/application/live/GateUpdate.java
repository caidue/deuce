package io.github.caidue.deuce.lab.application.live;

/**
 * The gateway answered one booking attempt in a rush (ADR 0014): {@code status} 201 or 202 (the hold worked), 409 (the
 * court was taken), 429 (turned back by the gate), or something else for an error.
 */
public record GateUpdate(String playerId, String courtId, int status) {}
