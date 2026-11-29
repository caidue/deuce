import { Component, computed, input, output } from '@angular/core';
import { SAGAS, Saga, SagaType, saga, switches } from './lab-types';

/** Where a corner sits: x = communication (sync left), y = consistency (atomic top), z = coordination (orchestrated front). */
const ORIGIN = { x: 92, y: 62 };
const X = { x: 104, y: 0 };
const Y = { x: 0, y: 84 };
const Z = { x: 56, y: -40 };

interface Corner {
  saga: Saga;
  x: number;
  y: number;
}

function point(bx: number, by: number, bz: number): { x: number; y: number } {
  return { x: ORIGIN.x + bx * X.x + by * Y.x + bz * Z.x, y: ORIGIN.y + bx * X.y + by * Y.y + bz * Z.y };
}

function corner(s: Saga): Corner {
  return { saga: s, ...point(s.sync ? 0 : 1, s.atomic ? 0 : 1, s.orchestrated ? 0 : 1) };
}

const poly = (...corners: [number, number, number][]) =>
  corners.map(([x, y, z]) => point(x, y, z)).map((p) => `${p.x},${p.y}`).join(' ');

/**
 * The saga cube (docs/VISUAL_DESIGN.md): the three switches are its axes and every corner is one saga. Click a corner
 * to pick it. Horror Story, the anti-pattern, is marked red.
 */
@Component({
  selector: 'deuce-saga-cube',
  template: `
    <svg viewBox="0 0 340 172" role="radiogroup" aria-label="Saga cube">
      <polygon class="face top" [attr.points]="faces.top" />
      <polygon class="face right" [attr.points]="faces.right" />
      <polygon class="face front" [attr.points]="faces.front" />
      @for (edge of edges; track $index) {
        <line [attr.x1]="edge[0].x" [attr.y1]="edge[0].y" [attr.x2]="edge[1].x" [attr.y2]="edge[1].y" [class.back]="edge[2]" />
      }
      @for (c of corners; track c.saga.id) {
        <g class="corner" [class.selected]="c.saga.id === selected()" [class.bad]="c.saga.id === 'horror-story'"
           [class.disabled]="disabled()" (click)="pick(c.saga.id)" (keydown.enter)="pick(c.saga.id)"
           role="radio" tabindex="0" [attr.aria-checked]="c.saga.id === selected()"
           [attr.aria-label]="c.saga.name + ', ' + label(c.saga)">
          <circle class="hit" [attr.cx]="c.x" [attr.cy]="c.y" r="15" />
          <circle class="halo" [attr.cx]="c.x" [attr.cy]="c.y" r="12" />
          <circle class="dot" [attr.cx]="c.x" [attr.cy]="c.y" r="6" />
          <text [attr.x]="c.x + place[c.saga.id].dx" [attr.y]="c.y + place[c.saga.id].dy"
                [attr.text-anchor]="place[c.saga.id].anchor">{{ c.saga.name }}</text>
        </g>
      }
    </svg>
    <dl class="axes">
      <div><dt>→</dt><dd>sync <span>to</span> async</dd></div>
      <div><dt>↓</dt><dd>atomic <span>to</span> eventual</dd></div>
      <div><dt>↗</dt><dd>orchestrated <span>to</span> choreographed</dd></div>
    </dl>
  `,
  styles: `
    :host {
      display: block;
    }
    svg {
      width: 100%;
      display: block;
      overflow: visible;
    }
    .face {
      stroke: none;
    }
    .face.top {
      fill: color-mix(in oklab, var(--brand) 14%, var(--surface));
    }
    .face.front {
      fill: color-mix(in srgb, var(--brand) 20%, transparent);
    }
    .face.right {
      fill: color-mix(in srgb, var(--brand) 34%, transparent);
    }
    line {
      stroke: var(--ink);
      stroke-width: 1.5;
      stroke-linecap: round;
    }
    line.back {
      stroke-dasharray: 3 4;
      opacity: 0.4;
    }
    .corner {
      cursor: pointer;
      outline: none;
    }
    .corner.disabled {
      cursor: not-allowed;
    }
    .hit {
      fill: transparent;
    }
    .halo {
      fill: var(--brand);
      opacity: 0;
      transition: opacity 0.2s;
    }
    .dot {
      fill: var(--surface);
      stroke: var(--ink);
      stroke-width: 1.6;
      transition:
        r 0.2s,
        fill 0.2s;
    }
    .corner:hover:not(.disabled) .dot,
    .corner:focus-visible .dot {
      fill: var(--brand);
    }
    .corner.selected .halo {
      opacity: 0.55;
      animation: halo 2.4s ease-in-out infinite;
      transform-box: fill-box;
      transform-origin: center;
    }
    .corner.selected .dot {
      fill: var(--brand);
      r: 7.5;
      stroke-width: 2;
    }
    .corner.bad .dot {
      stroke: var(--fail);
    }
    text {
      font: 600 12px var(--sans);
      fill: var(--ink-2);
      paint-order: stroke;
      stroke: var(--surface);
      stroke-width: 4px;
      stroke-linejoin: round;
    }
    .corner.selected text {
      fill: var(--ink);
      font-weight: 800;
    }
    .corner.bad text {
      fill: var(--fail-ink);
    }
    .axes {
      display: flex;
      flex-wrap: wrap;
      gap: 4px 14px;
      margin: 6px 0 0;
      font: 500 11px/1.3 var(--mono);
      color: var(--ink-2);
    }
    .axes div {
      display: flex;
      gap: 5px;
    }
    dt {
      font-weight: 700;
      color: var(--ink);
    }
    dd {
      margin: 0;
    }
    dd span {
      color: var(--muted);
    }
    @keyframes halo {
      50% {
        transform: scale(1.25);
        opacity: 0.25;
      }
    }
  `,
})
export class SagaCube {
  readonly selected = input.required<SagaType>();
  readonly disabled = input(false);
  readonly selectedChange = output<SagaType>();

  protected readonly corners = SAGAS.map(corner);
  protected readonly faces = {
    top: poly([0, 0, 0], [1, 0, 0], [1, 0, 1], [0, 0, 1]),
    right: poly([1, 0, 0], [1, 0, 1], [1, 1, 1], [1, 1, 0]),
    front: poly([0, 0, 0], [1, 0, 0], [1, 1, 0], [0, 1, 0]),
  };
  /** Edges join corners that differ in one switch; the three at the hidden corner (sync, eventual, choreographed) are dashed. */
  protected readonly edges: [Corner, Corner, boolean][] = this.corners.flatMap((a, i) =>
    this.corners
      .slice(i + 1)
      .filter((b) => differences(a.saga, b.saga) === 1)
      .map((b) => [a, b, hidden(a.saga) || hidden(b.saga)] as [Corner, Corner, boolean]),
  );
  protected readonly current = computed(() => saga(this.selected()));
  protected readonly label = switches;

  /** Labels sit outside the cube's outline; the two corners inside it (Fantasy Fiction, Time Travel) inside a face. */
  protected readonly place: Record<SagaType, { dx: number; dy: number; anchor: string }> = {
    epic: { dx: -12, dy: 4, anchor: 'end' },
    'fairy-tale': { dx: -12, dy: 4, anchor: 'end' },
    'phone-tag': { dx: -10, dy: -7, anchor: 'end' },
    'horror-story': { dx: 11, dy: -6, anchor: 'start' },
    anthology: { dx: 12, dy: 4, anchor: 'start' },
    parallel: { dx: 11, dy: 13, anchor: 'start' },
    'fantasy-fiction': { dx: -9, dy: 18, anchor: 'end' },
    'time-travel': { dx: 0, dy: 20, anchor: 'middle' },
  };

  protected pick(id: SagaType): void {
    if (!this.disabled()) this.selectedChange.emit(id);
  }
}

function differences(a: Saga, b: Saga): number {
  return (['sync', 'atomic', 'orchestrated'] as const).filter((k) => a[k] !== b[k]).length;
}

function hidden(s: Saga): boolean {
  return s.sync && !s.atomic && !s.orchestrated;
}
