package io.github.caidue.deuce.tournament.domain;

/** Where an entry stands: in the draw at rank {@code position}, or at place {@code position} on the waitlist. */
public record Standing(EntryStatus status, int position) {}
