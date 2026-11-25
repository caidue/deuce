/**
 * Global pixel palette (see docs/VISUAL_DESIGN.md §6).
 * Shared by Phaser scenes (numeric) and CSS (mirrored as custom properties in styles.css).
 */
export const PALETTE = {
  ink: 0x1b1b2f,
  paper: 0xf4ecd6,
  grass: 0x8fd16a,
  grassDark: 0x4f9a3f,
  clay: 0xd9733f,
  hard: 0x3f7fbf,
  line: 0xf8f8f0,
  sync: 0x3d8bd8,
  async: 0xf2c94c,
  ok: 0x3fae5a,
  fail: 0xd64545,
  undo: 0xb24fc6,
} as const;

export type PaletteColor = keyof typeof PALETTE;
