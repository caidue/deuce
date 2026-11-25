package io.github.caidue.deuce.booking.adapter.in.rest;

/** Error body in the shape of RFC 9457 problem details. {@code type} is a stable machine-readable code. */
public record Problem(String type, String title, int status, String detail) {}
