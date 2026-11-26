/**
 * Tile layout of the placeholder club (20×12 tiles of 16px, Kenney Tiny Town indices).
 * One building per service the saga touches, plus the Kafka post office (docs/VISUAL_DESIGN.md §3).
 * Placeholder: will be replaced by a Tiled map (docs/VISUAL_DESIGN.md §7).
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
export const DOORS = { booking: 2, player: 7, kafka: 12, payment: 17 } as const;
export type Place = keyof typeof DOORS;

/** Buildings: 3×3 tiles (roof top, roof bottom, wall). */
const RED_ROOF = [[52, 53, 54], [64, 65, 66]];
const GREY_ROOF = [[48, 49, 50], [60, 61, 62]];
const WOOD_WALL = [84, 85, 84];
const STONE_WALL = [88, 89, 88];

export const BUILDINGS = [
  { id: 'booking', label: 'Club', col: 1, roof: RED_ROOF, wall: WOOD_WALL },
  { id: 'player', label: 'Players', col: 6, roof: RED_ROOF, wall: WOOD_WALL },
  { id: 'kafka', label: 'Kafka', col: 11, roof: GREY_ROOF, wall: STONE_WALL },
  { id: 'payment', label: 'Bank', col: 16, roof: GREY_ROOF, wall: STONE_WALL },
] as const;
const BUILDING_TOP_ROW = 2;

/** Small trees (28) and bushes (5). */
const DECORATION: [row: number, col: number, tile: number][] = [
  [0, 0, 28], [0, 5, 5], [0, 10, 28], [0, 15, 5], [0, 19, 28], [1, 19, 5],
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
