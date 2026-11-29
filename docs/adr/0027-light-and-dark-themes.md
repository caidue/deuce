# 0027: Light and dark themes, with a palette of our own

- Status: accepted
- Date: 2026-11-29

## Context

The isometric look of ADR 0026 used warm cream paper, pastel solids and black ink outlines. The isometric explainers it took its spirit from use the same colours, so the lab looked copied rather than designed. A dark, floodlit "night session" look was one idea for making it Deuce's own, but a dark page does not suit every reader or every screen.

## Options

1. **Switch to dark only.** Distinct, but forces one look on everyone, and screenshots on light pages (README, slides) get heavy.
2. **Light and dark themes, both with a palette of our own.** Two sets of tokens; everything has to take its colours from them.

## Decision

Option 2.

- **Themes.** `data-theme="light" | "dark"` on `<html>`. A switch in the top bar flips it, and the choice is kept in `localStorage` (`deuce.theme`). Without a choice the theme follows `prefers-color-scheme`, also when the system setting changes. A small inline script in `index.html` sets the attribute before the first paint, so the page never flashes the wrong theme. `ThemeService` (`src/app/ui/theme.ts`) takes over from there.
- **Light.** The background is a cool court white (`#eaefec`) instead of cream. The solids are clear mid tones, not pastels, so the components tell apart at a glance. The brand colour is tennis-ball optic yellow (`#dcf23c`). Message colours are more saturated and further apart: REST `#2563eb`, Kafka `#e08600`, compensation `#7c3aed`, refused `#de2b3a`, done `#129447`.
- **Dark (night session).** Deep slate (`#0a1015`) with outlines like court lines (light, slightly transparent). The solids are deep tones; soft shadows replace the hard offset shadows, and lifted buttons glow faintly in the brand colour. The same five message colours, brighter.
- **Tokens only.** Components use variables, never colours of their own:
  - `--edge`: outlines of solids and pressable things.
  - `--lift-*`: the shadow that makes something look pressable.
  - `--inverse*`: tooltips and the infrastructure strip.
  - `--on-c`, `--on-brand`, `--selected`: text on a colour.
  - `--cast`, `--sheen-*`, `--shelf-*`, `--record-*`: the map.
- **Solids.** A solid's colours are `--top`, `--side` and `--dark`, set per theme by `[data-solid=<name>]` in `styles.css`. `topology.ts` names the set, and the map mixes each side face with `color-mix(in oklab, …)` by how far it turns from the light. Kafka records take their message's colour the same way.

## Consequences

- A new colour is a token in both themes, or it is missing in one. A hard-coded colour in a component shows up as a bug in the other theme.
- The map no longer mixes colours in TypeScript. It relies on `color-mix()` (Chrome 111, Firefox 113, Safari 16.2).
- README screenshots are of the light theme, plus one of the dark.
