---
type: Playbook
title: Knowledge base maintenance
description: When and how to update this Open Knowledge Format bundle after a change.
tags: [conventions, okf, documentation]
status: stable
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-11-25T15:30:00Z"
---

# When

After every significant change: new or changed service behaviour, new technology or version, new domain concept, changed operations, new ADR.

# How

1. Edit the affected concept files, or add a new file (one concept per file).
2. Frontmatter: `type` is required. Also set `title`, a one-sentence `description`, `tags`, `status` (`draft` for planned, `stable` for implemented, `deprecated` plus `superseded_by` for retired) and `generated` (`by`, `at` as RFC 3339 with offset). Bump `generated.at` only for meaningful content changes.
3. Add or update the entry in the folder `index.md`: `* [Title](file.md) - description`.
4. Add a dated entry to the folder `log.md`, newest first, `## YYYY-MM-DD` headings.
5. Link related concepts with normal relative markdown links. No wiki links.
6. Commit with scope `context`, e.g. `docs(context): add saga telemetry concept`.

# Spec

OKF v0.3: https://github.com/open-knowledge-format/open-knowledge-format. Reserved file names: `index.md`, `log.md`. Only the root `index.md` has frontmatter (`okf_version`, `title`, `description`).
