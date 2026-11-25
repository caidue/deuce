---
type: Convention
title: Commit messages
description: Commits follow concise Conventional Commits and are pushed only by the repository owner.
tags: [conventions, git]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T15:30:00Z"
---

# Format

`<type>(<optional scope>): <short summary>`, lower case, imperative, no trailing period. Body only when the why is not obvious.

Types: `feat`, `fix`, `refactor`, `test`, `docs`, `build`, `ci`, `chore`, `perf`.
Scopes: a service (`booking`), `frontend`, `infra`, `context`, `assets`.

# Examples

- `feat(booking): add redis slot hold`
- `docs(context): describe outbox flow`
- `ci: add build and test workflow`

# Pushing

Agents commit locally in small steps. The owner reviews and pushes.
