import { COS30, SIN30, elbow, length, pointAt, polygon, prism, project, roundedRect } from './iso';

describe('isometric geometry', () => {
  it('projects u to the lower right, v to the lower left and z up', () => {
    expect(project(1, 0, 0, 10)).toEqual({ x: 10 * COS30, y: 10 * SIN30 });
    expect(project(0, 1, 0, 10)).toEqual({ x: -10 * COS30, y: 10 * SIN30 });
    expect(project(0, 0, 1, 10)).toEqual({ x: 0, y: -10 });
  });

  it('shows the two faces of a box that look at the viewer, lit left and shaded right, with one sharp edge', () => {
    const box = prism({ x: 0, y: 0 }, [[-1, -1], [1, -1], [1, 1], [-1, 1]], 1, 10);
    expect(box.sides.map((f) => f.shade).sort()).toEqual([0, 1]);
    expect(box.edges).toHaveLength(1);
    expect(box.topCenter.y).toBeCloseTo(-10);
  });

  it('draws round shapes without sharp edges', () => {
    expect(prism({ x: 0, y: 0 }, polygon(1, 28), 1).edges).toHaveLength(0);
    expect(prism({ x: 0, y: 0 }, roundedRect(2, 2, 0.4), 1).edges).toHaveLength(0);
  });

  it('routes along the two axes with one bend, from start to end', () => {
    const a = { x: 0, y: 0 };
    const b = { x: 100, y: 0 };
    const route = elbow(a, b, 'u');
    expect(route[0]).toEqual(a);
    expect(route.at(-1)).toEqual(b);
    expect(Math.max(...route.map((p) => p.y))).toBeGreaterThan(0);   // first along u: down, then up
    expect(pointAt(route, 0)).toEqual(a);
    expect(pointAt(route, 1)).toEqual(b);
    expect(length(route)).toBeGreaterThan(100);
  });
});
