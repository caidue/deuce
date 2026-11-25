# 0001: Record architecture decisions

- Status: accepted
- Date: 2026-11-25

## Context

Deuce is a learning project about architectural trade-offs. The reasoning behind a decision is as valuable as the code, and it is lost if it only lives in commit messages or conversations.

## Decision

Every significant decision is recorded as an ADR in `docs/adr/`, using the short MADR-style template in `0000-template.md`. ADRs are numbered, never deleted, and superseded by newer ADRs when a decision changes.

## Consequences

- Reviewers (and coding agents) can follow why the system looks the way it does.
- Writing an ADR forces an explicit list of options and trade-offs, which is the main learning goal.
- The knowledge base in `context/` links to ADRs instead of repeating them.
