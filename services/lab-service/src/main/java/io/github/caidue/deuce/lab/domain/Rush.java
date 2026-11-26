package io.github.caidue.deuce.lab.domain;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * What happened at the gate in a rush (ADR 0014): every attempt every group made, in the order they were answered.
 *
 * @param attempts one per answer of the gateway
 */
public record Rush(List<Attempt> attempts) {

    public static final String ONE_GROUP_PER_COURT = "each court goes to one group";

    /**
     * {@code player}: the group's first player, whose bucket the gateway counted. {@code sentAt} starts the latency of a
     * winner's saga; a sync saga answers only when it is done.
     */
    public record Attempt(String player, String court, int status, UUID bookingId, Instant sentAt, Instant answeredAt) {

        public Attempt {
            Objects.requireNonNull(player, "player");
            Objects.requireNonNull(court, "court");
            Objects.requireNonNull(sentAt, "sentAt");
            Objects.requireNonNull(answeredAt, "answeredAt");
        }

        public boolean won() {
            return status == 201 || status == 202 || status == 504;
        }
    }

    public Rush {
        attempts = List.copyOf(attempts);
    }

    public List<Attempt> winners() {
        return attempts.stream().filter(Attempt::won).toList();
    }

    /** The first group that got a court: the lab follows its saga. */
    public Optional<Attempt> firstWinner() {
        return winners().stream().min(Comparator.comparing(Attempt::answeredAt));
    }

    public long count(int status) {
        return attempts.stream().filter(a -> a.status() == status).count();
    }

    /** Every court has exactly one winner, and nobody else got one. */
    public InvariantCheck oneGroupPerCourt(List<String> courts) {
        List<String> won = winners().stream().map(Attempt::court).toList();
        boolean holds = won.size() == courts.size() && won.containsAll(courts);
        return new InvariantCheck(ONE_GROUP_PER_COURT, holds,
                "%d groups won %s; %d attempts found the court taken, %d were turned back at the gate, %d failed"
                        .formatted(won.size(), won.stream().sorted().toList(), count(409), count(429),
                                attempts.stream().filter(a -> !a.won() && a.status() != 409 && a.status() != 429).count()));
    }
}
