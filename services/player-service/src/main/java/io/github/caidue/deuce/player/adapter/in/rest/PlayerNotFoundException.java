package io.github.caidue.deuce.player.adapter.in.rest;

class PlayerNotFoundException extends RuntimeException {

    PlayerNotFoundException(String playerId) {
        super("No player " + playerId);
    }
}
