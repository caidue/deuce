---
type: Domain Concept
title: Tournaments
description: Club tournaments, entry lists ranked by rating, the draw and the waitlist (tournament-service, ADR 0017).
tags: [domain, tournament, waitlist, redis, ranking]
status: stable
resource: ../../docs/adr/0017-tournament-entry-lists.md
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-26T21:30:00Z"
---

# Rules

- A tournament has a **draw** of 2 to 128 places, an entry deadline (`entriesCloseAt`) and a start (`startsAt`).
- Only **members** enter (NOT_A_MEMBER). Entries are taken until the deadline (ENTRIES_CLOSED); withdrawals are allowed until the start (TOURNAMENT_STARTED), also after the deadline.
- The **entry list** ranks by the [player](tennis-club.md)'s **rating** (player-service, 0 to 3000, default 1000, frozen at entry), then by entry order. The first `drawSize` entries are in the draw; the rest wait in order (the **waitlist**).
- A stronger late entrant moves the weakest player of a full draw to the waitlist (**MOVED_TO_WAITLIST**). A withdrawal from the draw moves the first waiting player up (**MOVED_INTO_DRAW**).
- A player who withdrew may enter again, at the back of their rating.

# Mechanism

- Postgres is the truth: one row lock per tournament decides entries one after the other, and the plain-Java `EntryList` ranks them.
- [Redis](../technology/redis.md) serves the reads: hash `tournament:<id>` and sorted set `tournament:<id>:entries`, rewritten in full under the lock. If Redis lacks a list, reads fall back to SQL.
- Each status change is a `TournamentEntryChanged.v1` on `tournament.events` (outbox), and notification-service tells the player.

# API

`POST /tournaments`, `GET /tournaments`, `GET /tournaments/{id}` (tournament, draw, waitlist), `POST /tournaments/{id}/entries` (`{playerId}`), `GET /tournaments/{id}/entries/{playerId}`, `POST …/entries/{playerId}/withdrawal`. Contract: `contracts/openapi/tournament-service.yaml`.

# In the lab

Scenario `TOURNAMENT_ENTRIES` (ADR 0019): 16 members enter a draw of 8 at once; the lab streams the board after every answer and checks the draw, the order and the move up after the top seed withdraws. The lab records every board (`run_board`), so a tournament run replays like a saga (ADR 0020).
