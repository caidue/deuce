package io.github.caidue.deuce.lab.application.live;

/** kind LATENCY or CUT on a link such as orchestrator-to-payment; active false when it ended. */
public record FaultUpdate(String link, String kind, int millis, boolean active) {}
