# 0014: Rush hour, the gateway and rate limiting

- Status: accepted
- Date: 2026-11-27

## Context

Phase 5 adds the rush hour (docs/PLAN.md §4): Sunday 10:00, 200 players want four courts at the same moment. Two things must hold. Every court goes to exactly one group, and the losers cost nothing (no charge, no quota, no hold). And a client that keeps hammering the booking button must not take the club down for everyone else. Until now clients called the services directly, and the gateway module was an empty shell.

## Options

**Routing**

1. An off-the-shelf proxy (Envoy, Nginx, Kong). It is powerful, but it is one more runtime to configure, and its rate limiting needs its own plugin.
2. A Quarkus service that forwards with **Vert.x HTTP Proxy** (`vertx-http-proxy`, managed by the Quarkus BOM). This matches the stack, and the limiter can be plain Java.

**Rate limiting**

1. In memory per gateway instance. It is simple, but with two instances a player gets twice the limit.
2. A token bucket per player in **Redis with Bucket4j** (`bucket4j_jdk17-lettuce`, compare-and-swap on the bucket's state). It is shared by every instance and is an established library. It needs a Lettuce client next to Quarkus' own Redis client.
3. A hand-written token-bucket Lua script on the Quarkus Redis client. That would be one client and little code, but it is a mechanism we would own (CLAUDE.md: prefer established libraries).

## Decision

Routing option 2 and rate-limiting option 2.

- **Routing.** The gateway (port 8080) forwards the public path prefixes of each service: `/courts`, `/bookings`, `/doubles-bookings` → booking; `/players` → player; `/notifications`, `/weather`, `/lab`. Internal participant APIs (`/charges`, `/quota-reservations`, the call chain) are not exposed. The gateway has no domain, so it is no hexagon. It has the packages `routing`, `ratelimit` and `config`.
- **Rate limiting.** Only booking attempts are limited (POST on `/bookings` and `/doubles-bookings`); reads, confirmations and cancellations pass. Each player has a bucket of 5 attempts that refills one per second, keyed by the `X-Player-Id` header (there is no login yet) or else the client address. Without a token the gateway answers `429` with `Retry-After` and a problem body of type `RATE_LIMITED`, and the service never sees the request. If Redis cannot answer, the request passes (fail open). The limit protects against bursts; correctness comes from the slot holds and the sagas.
- **Contention** stays where it was: the Redis hold (`SET NX PX`) decides who gets a court, before any saga starts (except Epic, see below).
- **Capacity.** A burst grows every connection pool to its maximum, so the maximums are now explicit: each service's Postgres pool is capped at 30 (6 services with a database × 30, plus Debezium, fits `max_connections=300`), and booking-service's Redis pool has 32 connections and 512 waiting requests.

**Measured (2026-11-27, `RushHourSimulation`).** 50 groups (200 players) at once through the gateway for one Sunday 10:00 slot. Each group tries the four courts twice round until a hold works.

- **Before the capacity fix**, the rush broke things outside the sagas. Redis' default pool (6 connections, 24 waiting) turned the burst into 500s. Postgres ran out of connections, because the pools grew to 50 each against `max_connections=100`. Phone Tag then confirmed none of its winners, and Time Travel only 1 of 4.
- **After the fix**, all eight variants have exactly 4 winners and all 4 are confirmed, with 0 errors. 230 attempts found the court taken (409). 138 were turned back by the gateway (429), because groups that lost every court kept clicking.
- **Epic is different.** Its orchestrator makes the hold inside the workflow, so every attempt starts a workflow first: 372 workflows to hand out 4 courts, 6.6 s until everyone had an answer. The other variants hold before their saga starts: 4 sagas, 0.4 to 1 s for the sync and eventual variants. Fantasy Fiction (7.6 s) and Horror Story (2.3 s) are slower because the winners wait for their whole async saga. Epic's slow answers also meant its groups got no 429s: the bucket refilled while they waited.

## Consequences

- Clients get one address and a fair share. The lab and the services still talk to each other directly.
- The gateway holds a second Redis client (Lettuce, for Bucket4j). Its connection must stay healthy, but losing it only loosens the limit.
- The player id in a header can be forged until there is a login. Then the bucket key becomes the authenticated player.
- Pool sizes are now part of the design: a new service must fit its pool into Postgres' `max_connections`.
- Epic's orchestrator-side hold makes contention expensive. A variant that wants to survive a rush should hold before it starts the saga.
- The lab plays it as scenario `RUSH_HOUR`: twelve groups rush one Sunday 10:00 slot through the gateway (`deuce.lab.gateway-url`). The run follows the first winner's saga like any run and adds two checks: "each court goes to one group" (with the counts of 409s and 429s) and "every winner is confirmed". Every answer of the gate goes to the live stream (`type: gate`), and the UI shows it at the club's gate: a gatekeeper, ✓, ✗ and a red ! per answer, and a running tally. Replays do not show the gate, because gate answers are not recorded.
