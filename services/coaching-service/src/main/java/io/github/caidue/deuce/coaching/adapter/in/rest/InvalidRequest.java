package io.github.caidue.deuce.coaching.adapter.in.rest;

/** A request the contract does not allow: answered as 400 with the problem type. */
class InvalidRequest extends RuntimeException {

    final String type;

    InvalidRequest(String type, String detail) {
        super(detail);
        this.type = type;
    }
}
