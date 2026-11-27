/**
 * Isometric geometry for the system map (docs/VISUAL_DESIGN.md): plan coordinates u (to the lower right) and v (to the
 * lower left) plus a height z, projected at 30°. Shapes are prisms over a plan outline, so boxes, hexagons and cylinders
 * share one drawing routine and one shading rule.
 */
export const COS30 = Math.cos(Math.PI / 6);
export const SIN30 = 0.5;

export interface Point {
  x: number;
  y: number;
}

/** Pixels per plan unit. */
export const UNIT = 30;

/** Screen offset of a plan offset (u, v) at height z. */
export function project(u: number, v: number, z = 0, k = UNIT): Point {
  return { x: (u - v) * COS30 * k, y: (u + v) * SIN30 * k - z * k };
}

/** A plan position (u, v) on the stage, whose plan origin sits at the screen point `origin`. */
export function place(u: number, v: number, origin: Point, k = UNIT): Point {
  const p = project(u, v, 0, k);
  return { x: origin.x + p.x, y: origin.y + p.y };
}

export type Plan = [u: number, v: number][];

/** A rounded rectangle w × d around the plan origin, counter-clockwise, with `segments` per corner. */
export function roundedRect(w: number, d: number, r: number, segments = 4): Plan {
  const corners: [number, number, number][] = [
    [w / 2 - r, d / 2 - r, 0],
    [-w / 2 + r, d / 2 - r, 90],
    [-w / 2 + r, -d / 2 + r, 180],
    [w / 2 - r, -d / 2 + r, 270],
  ];
  const plan: Plan = [];
  for (const [cu, cv, start] of corners) {
    for (let i = 0; i <= segments; i++) {
      const a = ((start + (90 * i) / segments) * Math.PI) / 180;
      plan.push([cu + r * Math.cos(a), cv + r * Math.sin(a)]);
    }
  }
  return plan;
}

/** A regular polygon (a hexagon for 6 sides, a cylinder for many) of radius r, counter-clockwise. */
export function polygon(r: number, sides: number, rotation = 0): Plan {
  return Array.from({ length: sides }, (_, i) => {
    const a = rotation + (2 * Math.PI * i) / sides;
    return [r * Math.cos(a), r * Math.sin(a)] as [number, number];
  });
}

export interface Face {
  points: string;
  /** 0 for a face that looks to the lower left (lit), 1 for one that looks to the lower right (shaded). */
  shade: number;
}

export interface Solid {
  /** Side faces that face the viewer. */
  sides: Face[];
  top: string;
  /** Silhouette, for the ink outline. */
  outline: string;
  /** Vertical edges between two visible faces that meet at a sharp angle. */
  edges: string[];
  /** Centre of the top face. */
  topCenter: Point;
}

const fmt = (p: Point) => `${p.x.toFixed(1)},${p.y.toFixed(1)}`;

/** A prism of height h over `plan`, standing with its plan origin on the screen point `at`. */
export function prism(at: Point, plan: Plan, h: number, k = UNIT): Solid {
  const ccw = signedArea(plan) > 0 ? plan : [...plan].reverse();
  const screen = (u: number, v: number, z: number): Point => {
    const p = project(u, v, z, k);
    return { x: at.x + p.x, y: at.y + p.y };
  };
  const bottom = ccw.map(([u, v]) => screen(u, v, 0));
  const top = ccw.map(([u, v]) => screen(u, v, h));
  const sides: Face[] = [];
  const visible: boolean[] = [];
  ccw.forEach(([u1, v1], i) => {
    const [u2, v2] = ccw[(i + 1) % ccw.length];
    const len = Math.hypot(u2 - u1, v2 - v1) || 1;
    // Outward normal of a counter-clockwise outline; faces toward +u or +v look at the viewer.
    const nu = (v2 - v1) / len;
    const nv = -(u2 - u1) / len;
    const facing = nu + nv > 1e-6;
    visible.push(facing);
    if (!facing) return;
    const j = (i + 1) % ccw.length;
    sides.push({
      points: [bottom[i], bottom[j], top[j], top[i]].map(fmt).join(' '),
      shade: Math.min(1, Math.max(0, (nu - nv + 1) / 2)),
    });
  });
  // A sharp vertical edge where two visible faces meet at more than 40°.
  const edges: string[] = [];
  ccw.forEach((_, i) => {
    const prev = (i - 1 + ccw.length) % ccw.length;
    if (!visible[prev] || !visible[i]) return;
    if (turn(ccw[prev], ccw[i], ccw[(i + 1) % ccw.length]) > (40 * Math.PI) / 180) {
      edges.push(`M${fmt(bottom[i])}L${fmt(top[i])}`);
    }
  });
  const centre = ccw.reduce((c, [u, v]) => [c[0] + u / ccw.length, c[1] + v / ccw.length], [0, 0]);
  return {
    sides,
    top: top.map(fmt).join(' '),
    outline: hull([...bottom, ...top]).map(fmt).join(' '),
    edges,
    topCenter: screen(centre[0], centre[1], h),
  };
}

/** The outline of `plan` lying flat at height z, as an SVG path (for rings and footprints). */
export function flat(at: Point, plan: Plan, z = 0, k = UNIT): string {
  return (
    plan
      .map(([u, v], i) => {
        const p = project(u, v, z, k);
        return `${i ? 'L' : 'M'}${fmt({ x: at.x + p.x, y: at.y + p.y })}`;
      })
      .join('') + 'Z'
  );
}

/** Unit vectors of the two plan axes on screen. */
const U: Point = { x: COS30, y: SIN30 };
const V: Point = { x: -COS30, y: SIN30 };

/**
 * A route from a to b along the two isometric axes, with one bend: first along u (or v), then along the other one.
 * Returns the polyline with a rounded bend, sampled so packets can travel along it.
 */
export function elbow(a: Point, b: Point, first: 'u' | 'v' = 'u', radius = 14): Point[] {
  const dx = b.x - a.x;
  const dy = b.y - a.y;
  const t = (dx / COS30 + dy / SIN30) / 2;   // along U
  const q = (dy / SIN30 - dx / COS30) / 2;   // along V
  const corner = first === 'u' ? { x: a.x + U.x * t, y: a.y + U.y * t } : { x: a.x + V.x * q, y: a.y + V.y * q };
  return rounded([a, corner, b], radius);
}

/** Rounds the inner corners of a polyline with quadratic curves, sampled into short segments. */
export function rounded(points: Point[], radius: number): Point[] {
  const out: Point[] = [points[0]];
  for (let i = 1; i < points.length - 1; i++) {
    const [p, m, n] = [points[i - 1], points[i], points[i + 1]];
    const l1 = dist(p, m);
    const l2 = dist(m, n);
    if (l1 < 0.5 || l2 < 0.5) {
      out.push(m);
      continue;
    }
    const r = Math.min(radius, l1 / 2, l2 / 2);
    const p1 = lerp(m, p, r / l1);
    const p2 = lerp(m, n, r / l2);
    out.push(p1);
    for (let s = 1; s < 6; s++) {
      const t = s / 6;
      out.push({
        x: (1 - t) ** 2 * p1.x + 2 * (1 - t) * t * m.x + t ** 2 * p2.x,
        y: (1 - t) ** 2 * p1.y + 2 * (1 - t) * t * m.y + t ** 2 * p2.y,
      });
    }
    out.push(p2);
  }
  out.push(points[points.length - 1]);
  return out.filter((p, i, all) => i === 0 || dist(p, all[i - 1]) > 0.01);
}

/** SVG path data of a polyline. */
export function pathOf(points: Point[]): string {
  return points.map((p, i) => `${i ? 'L' : 'M'}${fmt(p)}`).join('');
}

export function length(points: Point[]): number {
  let total = 0;
  for (let i = 1; i < points.length; i++) total += dist(points[i - 1], points[i]);
  return total;
}

/** The point at fraction t (0..1) of the polyline's length. */
export function pointAt(points: Point[], t: number): Point {
  const target = Math.min(1, Math.max(0, t)) * length(points);
  let walked = 0;
  for (let i = 1; i < points.length; i++) {
    const step = dist(points[i - 1], points[i]);
    if (walked + step >= target) return lerp(points[i - 1], points[i], step ? (target - walked) / step : 0);
    walked += step;
  }
  return points[points.length - 1];
}

function dist(a: Point, b: Point): number {
  return Math.hypot(b.x - a.x, b.y - a.y);
}

function lerp(a: Point, b: Point, t: number): Point {
  return { x: a.x + (b.x - a.x) * t, y: a.y + (b.y - a.y) * t };
}

function signedArea(plan: Plan): number {
  return plan.reduce((sum, [u1, v1], i) => {
    const [u2, v2] = plan[(i + 1) % plan.length];
    return sum + u1 * v2 - u2 * v1;
  }, 0) / 2;
}

/** The angle by which the outline turns at b. */
function turn(a: [number, number], b: [number, number], c: [number, number]): number {
  const a1 = Math.atan2(b[1] - a[1], b[0] - a[0]);
  const a2 = Math.atan2(c[1] - b[1], c[0] - b[0]);
  let d = Math.abs(a2 - a1);
  if (d > Math.PI) d = 2 * Math.PI - d;
  return d;
}

/** Convex hull (monotone chain). */
function hull(points: Point[]): Point[] {
  const p = [...points].sort((a, b) => a.x - b.x || a.y - b.y);
  const cross = (o: Point, a: Point, b: Point) => (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x);
  const lower: Point[] = [];
  for (const q of p) {
    while (lower.length >= 2 && cross(lower[lower.length - 2], lower[lower.length - 1], q) <= 0) lower.pop();
    lower.push(q);
  }
  const upper: Point[] = [];
  for (const q of [...p].reverse()) {
    while (upper.length >= 2 && cross(upper[upper.length - 2], upper[upper.length - 1], q) <= 0) upper.pop();
    upper.push(q);
  }
  return [...lower.slice(0, -1), ...upper.slice(0, -1)];
}
