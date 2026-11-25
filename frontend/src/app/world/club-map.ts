/**
 * Tile layout of the placeholder club (20×12 tiles of 16px, Kenney Tiny Town indices).
 * Phase 0 placeholder: will be replaced by a Tiled map (docs/VISUAL_DESIGN.md §7).
 */
export const COLS = 20;
export const ROWS = 12;
export const TILE = 16;

const GRASS = 0;
const GRASS_VARIANTS = [1, 2];
const PATH = 25;
const EMPTY = -1;

/** Row of the main path and the columns of the building doors that connect to it. */
export const PATH_ROW = 6;
export const DOORS = { booking: 3, kafka: 10, payment: 16 } as const;

/** Buildings: 3×3 tiles (roof top, roof bottom, wall). */
const RED_ROOF = [[52, 53, 54], [64, 65, 66]];
const GREY_ROOF = [[48, 49, 50], [60, 61, 62]];
const WOOD_WALL = [84, 85, 84];
const STONE_WALL = [88, 89, 88];

export const BUILDINGS = [
  { id: 'booking', label: 'Booking', col: 2, roof: RED_ROOF, wall: WOOD_WALL },
  { id: 'kafka', label: 'Kafka', col: 9, roof: GREY_ROOF, wall: STONE_WALL },
  { id: 'payment', label: 'Payment', col: 15, roof: RED_ROOF, wall: STONE_WALL },
] as const;
const BUILDING_TOP_ROW = 2;

/** Small trees (28) and bushes (5). */
const DECORATION: [row: number, col: number, tile: number][] = [
  [0, 0, 28], [0, 7, 5], [0, 13, 28], [0, 19, 5], [1, 6, 28], [1, 18, 28],
  [8, 0, 5], [9, 2, 28], [10, 0, 28], [10, 4, 5], [8, 5, 28],
];

/** Deterministic pseudo-random grass so the map looks the same on every load. */
function grass(row: number, col: number): number {
  const h = (row * 73 + col * 151) % 17;
  return h < 2 ? GRASS_VARIANTS[h] : GRASS;
}

export function groundLayer(): number[][] {
  const doorCols: number[] = Object.values(DOORS);
  return Array.from({ length: ROWS }, (_, row) =>
    Array.from({ length: COLS }, (_, col) => {
      if (row === PATH_ROW) return PATH;
      if (row === PATH_ROW - 1 && doorCols.includes(col)) return PATH;
      return grass(row, col);
    }),
  );
}

export function objectLayer(): number[][] {
  const layer = Array.from({ length: ROWS }, () => Array<number>(COLS).fill(EMPTY));
  for (const b of BUILDINGS) {
    b.roof.forEach((tiles, i) => tiles.forEach((t, j) => (layer[BUILDING_TOP_ROW + i][b.col + j] = t)));
    b.wall.forEach((t, j) => (layer[BUILDING_TOP_ROW + 2][b.col + j] = t));
  }
  for (const [row, col, tile] of DECORATION) layer[row][col] = tile;
  return layer;
}
