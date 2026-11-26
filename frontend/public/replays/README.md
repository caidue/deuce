# Replays

Recorded lab runs (`GET /lab/runs/{id}`, format version 1, ADR 0011) that the UI plays without a backend.
Recorded on 2026-11-26 against the compose stack: scenario `PAYMENT_DECLINED` once per saga variant, and
`BANK_UNREACHABLE` with Epic (its `run.faults` window makes the replay show the fence while the link was cut),
`LESSON_COACH_UNREACHABLE` (the lesson saga, ADR 0019), `LESSON_CANCELLED` (its cancellation, ADR 0021) and `TOURNAMENT_ENTRIES` (its `boards`, ADR 0020).
Player ids are generated test players of the lab; no real data.
