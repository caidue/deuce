package io.github.caidue.deuce.tournament.adapter.in.rest;

/** A read found nothing: answered as 404 with the problem type. */
class NotFound extends RuntimeException {

    final String type;

    NotFound(String type, String detail) {
        super(detail);
        this.type = type;
    }
}
