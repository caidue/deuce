package io.github.caidue.deuce.booking.application.command.port;

/** Runs work after the request has been answered (eventual consistency without messaging). */
public interface BackgroundWork {

    void run(Runnable work);
}
