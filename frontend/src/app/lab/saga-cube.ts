import { Component, computed, input, output } from '@angular/core';
import { SAGAS, Saga, SagaType, saga, switches } from './lab-types';

/** Where a corner sits: x = communication (sync left), y = consistency (atomic top), z = coordination (orch. front). */
const ORIGIN = { x: 96, y: 76 };
const X = { x: 112, y: 0 };
const Y = { x: 0, y: 96 };
const Z = { x: 58, y: -46 };

interface Corner {
  saga: Saga;
  x: number;
  y: number;
}

function corner(s: Saga): Corner {
  const bx = s.sync ? 0 : 1;
  const by = s.atomic ? 0 : 1;
  const bz = s.orchestrated ? 0 : 1;
  return {
    saga: s,
    x: ORIGIN.x + bx * X.x + by * Y.x + bz * Z.x,
    y: ORIGIN.y + bx * X.y + by * Y.y + bz * Z.y,
  };
}

/**
 * The saga cube (docs/VISUAL_DESIGN.md §5): the three switches are its axes, every corner is one saga. Click a corner
 * or flip a switch to pick the variant. Horror Story, the anti-pattern, carries a skull.
 */
@Component({
  selector: 'deuce-saga-cube',
  template: `
    <svg viewBox="0 0 370 210" role="group" aria-label="Saga cube">
      @for (edge of edges; track $index) {
        <line [attr.x1]="edge[0].x" [attr.y1]="edge[0].y" [attr.x2]="edge[1].x" [attr.y2]="edge[1].y"
              [class.back]="!edge[0].saga.orchestrated && !edge[1].saga.orchestrated" />
      }
      @for (c of corners; track c.saga.id) {
        <g class="corner" [class.selected]="c.saga.id === selected()" (click)="pick(c.saga.id)"
           role="button" tabindex="0" [attr.aria-label]="c.saga.name + ', ' + label(c.saga)"
           [attr.aria-pressed]="c.saga.id === selected()" (keydown.enter)="pick(c.saga.id)">
          <rect [attr.x]="c.x - 5" [attr.y]="c.y - 5" width="10" height="10" />
          <text [attr.x]="c.x + (c.saga.sync ? -9 : 9)" [attr.y]="c.y + labelDy(c.saga)"
                [attr.text-anchor]="c.saga.sync ? 'end' : 'start'">
            {{ c.saga.id === 'horror-story' ? '☠ ' : '' }}{{ c.saga.name }}
          </text>
        </g>
      }
    </svg>
    <div class="switches">
      <button type="button" (click)="flip('sync')" [attr.aria-pressed]="current().sync">
        {{ current().sync ? 'SYNC' : 'ASYNC' }}
      </button>
      <button type="button" (click)="flip('atomic')" [attr.aria-pressed]="current().atomic">
        {{ current().atomic ? 'ATOMIC' : 'EVENTUAL' }}
      </button>
      <button type="button" (click)="flip('orchestrated')" [attr.aria-pressed]="current().orchestrated">
        {{ current().orchestrated ? 'ORCH.' : 'CHOREO.' }}
      </button>
    </div>
  `,
  styles: `
    svg {
      width: 100%;
      max-width: 360px;
      display: block;
    }
    line {
      stroke: var(--ink);
      stroke-width: 2;
    }
    line.back {
      stroke-dasharray: 4 3;
      opacity: 0.5;
    }
    .corner {
      cursor: pointer;
    }
    .corner rect {
      fill: var(--paper);
      stroke: var(--ink);
      stroke-width: 2;
    }
    .corner.selected rect {
      fill: var(--async);
    }
    .corner text {
      font-family: var(--pixel-font);
      font-size: 17px;
      fill: var(--ink);
    }
    .corner.selected text {
      text-decoration: underline;
    }
    .switches {
      display: flex;
      gap: 6px;
      margin-top: 6px;
    }
    button {
      font: inherit;
      font-size: 16px;
      flex: 1;
      background: var(--ink);
      color: var(--paper);
      border: 2px solid var(--ink);
      padding: 2px 4px;
      cursor: pointer;
    }
  `,
})
export class SagaCube {
  readonly selected = input.required<SagaType>();
  readonly selectedChange = output<SagaType>();

  protected readonly corners = SAGAS.map(corner);
  /** Edges join corners that differ in exactly one switch. */
  protected readonly edges: [Corner, Corner][] = this.corners.flatMap((a, i) =>
    this.corners
      .slice(i + 1)
      .filter((b) => differences(a.saga, b.saga) === 1)
      .map((b) => [a, b] as [Corner, Corner]),
  );
  protected readonly current = computed(() => saga(this.selected()));
  protected readonly label = switches;

  /** Back corners label above (atomic) or below (eventual); front corners beside, clear of the edges. */
  protected labelDy(s: Saga): number {
    if (s.orchestrated) return s.atomic ? 14 : -6;
    return s.atomic ? -9 : 18;
  }

  protected pick(id: SagaType): void {
    this.selectedChange.emit(id);
  }

  /** Flips one switch and moves to the corner with the other two unchanged. */
  protected flip(axis: 'sync' | 'atomic' | 'orchestrated'): void {
    const now = this.current();
    const next = SAGAS.find(
      (s) =>
        s[axis] !== now[axis] &&
        (['sync', 'atomic', 'orchestrated'] as const).every((a) => a === axis || s[a] === now[a]),
    );
    if (next) this.pick(next.id);
  }
}

function differences(a: Saga, b: Saga): number {
  return (['sync', 'atomic', 'orchestrated'] as const).filter((k) => a[k] !== b[k]).length;
}
