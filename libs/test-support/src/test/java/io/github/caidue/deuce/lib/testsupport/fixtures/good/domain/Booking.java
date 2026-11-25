package io.github.caidue.deuce.lib.testsupport.fixtures.good.domain;

public final class Booking {
    private final String id;
    private boolean held;

    public Booking(String id) {
        this.id = id;
    }

    public void hold() {
        if (held) throw new IllegalStateException("already held");
        held = true;
    }

    public String id() {
        return id;
    }
}
