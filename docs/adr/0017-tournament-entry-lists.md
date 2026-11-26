# 0017: Tournament entry lists ranked in Redis

- Status: accepted
- Date: 2026-11-26

## Context

Phase 5 lists tournament registration with a Redis sorted-set waitlist (docs/PLAN.md §3, `tournament-service`). A club tournament has a draw of a fixed size. Members enter until entries close and may withdraw until it starts. As in real entry lists, the strongest entrants get the places, not the fastest. A strong late entrant moves the weakest player of a full draw to the waitlist, and a withdrawal from the draw moves the first waiting player up. When entries open, many players enter at the same moment and keep asking where they stand.

Player ratings did not exist yet, although player-service owns them (PLAN §3).

## Options

**Where the list lives**

1. **Redis is the truth.** A Lua script adds the entry and returns the player moved to the waitlist, atomically. It is fast, but the entry must also reach Postgres and the outbox. That is a dual write: a failure between the two leaves Redis and the events disagreeing.
2. **Postgres is the truth; Redis is only for reads.** One row lock per tournament decides entries one at a time. The plain-Java `EntryList` ranks them, and the events go out through the outbox in the same transaction. The sorted set answers the reads, the draw and "where am I".
3. **Postgres only** (`ORDER BY rating DESC, sequence`). This is enough at club scale. But every "where am I" query hits the database during the entry rush, and the plan names the sorted set.

**How Redis follows**

- Update one member at a time (ZADD/ZREM) after the commit. Two commits can reach Redis in the wrong order, and a lost write is never repaired.
- **Rewrite the whole list under the tournament's lock, before the commit.** The writes of one tournament are then ordered, and every write repairs whatever was lost before.

## Decision

Option 2, rewriting the whole list under the lock.

- **Ratings.** player-service stores a rating per player: 0 to 3000, default 1000, kept by an update without one. It is served by the new `GET /players/{id}`. tournament-service reads membership and rating there before it takes the lock, so no lock is held across a remote call. The rating is frozen at entry.
- **Ranking.** Higher rating first; at equal rating, whoever entered first (`sequence` per tournament). The first `drawSize` (2 to 128) entries are in the draw.
- **Rules.** Members only (NOT_A_MEMBER 403), entries until `entriesCloseAt` (ENTRIES_CLOSED), withdrawals until `startsAt` (TOURNAMENT_STARTED). A withdrawn player may enter again, at the back of their rating.
- **Redis layout.** Hash `tournament:<id>` holds the tournament. Sorted set `tournament:<id>:entries` holds one member per active entry, scored `rating * 10^7 + (10^7 - 1 - sequence)`, so `ZREVRANGE` gives the ranking and the rating can be read back from the score. Each change rewrites both keys in one MULTI/EXEC. A Redis failure fails the command, so the list never quietly falls behind. If the database transaction then rolls back, a JTA synchronization drops the keys. Reads fall back to SQL whenever Redis lacks a list or cannot answer.
- **Events.** One `TournamentEntryChanged.v1` per player whose status changed (ENTERED, MOVED_TO_WAITLIST, MOVED_INTO_DRAW, WITHDRAWN) goes to `tournament.events` through the outbox. Places that only shift on the waitlist are not announced. notification-service tells the player.
- **Contracts.** `contracts/openapi/tournament-service.yaml` defines the API, served on port 8108 and through the gateway at `/tournaments`. The event schema is in `contracts/events/tournament/`, and Pacts cover tournament → player and notification → tournament events.

## Consequences

- `TournamentSystemTest` has 20 members enter a draw of 8 at once through the gateway. The 8 highest ratings end up in the draw whatever order the entries arrived in. A withdrawal moves the first waiting player up, and every change reaches Kafka.
- The lock serializes one tournament's entries. That is fine for a club; a national event would need sharded lists.
- Redis can briefly show a list one change ahead of the database (a rolled-back write, before the synchronization drops it), never behind.
- Ratings change elsewhere later (results, coaching). An entry keeps the rating it entered with.
