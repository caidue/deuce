package io.github.caidue.deuce.tournament.adapter.out.redis;

import java.util.UUID;

/**
 * Key layout of the ranked entry lists (ADR 0017): a hash {@code tournament:<id>} with the tournament, and a sorted
 * set {@code tournament:<id>:entries} with one member per active entry. The score orders like EntryList.RANKING,
 * highest first: {@code rating * 10^7 + (10^7 - 1 - sequence)}, so equal ratings rank by entry order and the
 * rating can be read back from the score. Exact as a double up to rating 3000 and 10^7 entries per tournament.
 */
final class RedisKeys {

    static final double RATING_FACTOR = 10_000_000d;

    private RedisKeys() {}

    static String tournament(UUID tournamentId) {
        return "tournament:" + tournamentId;
    }

    static String entries(UUID tournamentId) {
        return tournament(tournamentId) + ":entries";
    }

    static double score(int rating, long sequence) {
        return rating * RATING_FACTOR + (RATING_FACTOR - 1 - sequence);
    }

    static int rating(double score) {
        return (int) Math.floor(score / RATING_FACTOR);
    }
}
