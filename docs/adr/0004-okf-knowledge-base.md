# 0004: Knowledge base in Open Knowledge Format

- Status: accepted
- Date: 2026-11-25

## Context

Knowledge about the domain, architecture and technology should be easy to find for humans and for coding agents, and should stay current as the project grows.

## Decision

`context/` is a bundle in the [Open Knowledge Format (OKF) v0.3](https://github.com/open-knowledge-format/open-knowledge-format): one markdown file per concept with YAML frontmatter (`type` required; `title`, `description`, `tags`, `generated`, `status` used), `index.md` and `log.md` per directory. It is updated after every significant change.

## Consequences

- Agents can load only the concepts they need instead of reading the whole repository.
- Every significant change needs a matching `context/` update and a `log.md` entry, or the knowledge base drifts.
- Plans (`docs/PLAN.md`) and decisions (`docs/adr/`) stay where they are; `context/` links to them.
