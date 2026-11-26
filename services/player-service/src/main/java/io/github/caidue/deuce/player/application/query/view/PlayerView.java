package io.github.caidue.deuce.player.application.query.view;

public record PlayerView(String id, String name, String membership, int rating, int maxOpenBookings, int openBookings) {}
