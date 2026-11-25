package io.github.caidue.deuce.booking.adapter.in.rest;

class UnknownSagaTypeException extends RuntimeException {

    UnknownSagaTypeException(String sagaType) {
        super("Unknown or missing X-Saga-Type '%s'. Supported: %s".formatted(sagaType, SagaTypeRouting.SUPPORTED));
    }
}
