package io.github.caidue.deuce.lab.domain;

/** One invariant of the doubles split payment, checked against the services after a run. */
public record InvariantCheck(String name, boolean holds, String detail) {}
