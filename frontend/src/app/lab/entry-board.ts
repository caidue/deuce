import { Component, computed, inject } from '@angular/core';
import { MenuBox } from '../ui/menu-box';
import { BoardPlace, BoardUpdate } from './lab-types';
import { playerName } from './narration';
import { SagaLab } from './saga-lab';

/** How a place changed with the last update: entered, moved up into the draw, moved down to the waitlist. */
type Move = 'new' | 'up' | 'down' | null;

interface Row {
  place: number;
  name: string;
  rating: number | null;
  move: Move;
  latest: boolean;
}

/**
 * The club's entry board for a tournament run (ADR 0017, ADR 0019): the draw and the waitlist as tournament-service
 * serves them from Redis, updated after every entry. A stronger late entrant pushes the weakest of a full draw down
 * (↓); a withdrawal moves the first on the waitlist up (↑).
 */
@Component({
  selector: 'deuce-entry-board',
  imports: [MenuBox],
  template: `
    @if (lab.board(); as board) {
      <deuce-menu-box [title]="'Entry board · ' + board.name">
        <div class="columns">
          <section>
            <h3>Draw {{ board.draw.length }}/{{ board.drawSize }}</h3>
            @for (row of draw(); track row.place) {
              <div class="row" [class.latest]="row.latest" [class.up]="row.move === 'up'" [class.down]="row.move === 'down'">
                <span class="place">{{ row.place }}</span>
                <span class="name">{{ row.name }}</span>
                <span class="rating">{{ row.rating ?? '' }}</span>
                <span class="move">{{ symbol(row.move) }}</span>
              </div>
            }
          </section>
          <section>
            <h3>Waitlist {{ board.waitlist.length }}</h3>
            @for (row of waitlist(); track row.place) {
              <div class="row" [class.latest]="row.latest" [class.up]="row.move === 'up'" [class.down]="row.move === 'down'">
                <span class="place">{{ row.place }}</span>
                <span class="name">{{ row.name }}</span>
                <span class="rating">{{ row.rating }}</span>
                <span class="move">{{ symbol(row.move) }}</span>
              </div>
            } @empty {
              <span class="muted">Nobody waits.</span>
            }
          </section>
        </div>
      </deuce-menu-box>
    }
  `,
  styles: `
    .columns {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 16px;
    }
    h3 {
      font: inherit;
      margin: 0 0 4px;
      opacity: 0.7;
    }
    .row {
      display: grid;
      grid-template-columns: 1.6em 1fr auto 1em;
      gap: 6px;
      font-size: 18px;
    }
    .latest {
      background: var(--ink);
      color: var(--paper);
    }
    .up .move {
      color: var(--ok);
    }
    .down .move {
      color: var(--undo);
    }
    .rating,
    .place,
    .muted {
      opacity: 0.7;
    }
  `,
})
export class EntryBoard {
  protected readonly lab = inject(SagaLab);

  protected readonly draw = computed(() => {
    const board = this.lab.board();
    if (!board) return [];
    const rows = rowsOf(board.draw, board, this.lab.previousBoard(), 'draw');
    // Empty places of the draw, so a filling draw shows what is left.
    for (let place = rows.length + 1; place <= board.drawSize; place++) {
      rows.push({ place, name: '—', rating: null, move: null, latest: false });
    }
    return rows;
  });

  protected readonly waitlist = computed(() => {
    const board = this.lab.board();
    return board ? rowsOf(board.waitlist, board, this.lab.previousBoard(), 'waitlist') : [];
  });

  protected symbol(move: Move): string {
    return move === 'up' ? '↑' : move === 'down' ? '↓' : move === 'new' ? '+' : '';
  }
}

function rowsOf(places: BoardPlace[], board: BoardUpdate, previous: BoardUpdate | null, list: 'draw' | 'waitlist'): Row[] {
  return places.map((p, i) => ({
    place: i + 1,
    name: playerName(p.playerId),
    rating: p.rating,
    move: moveOf(p.playerId, previous, list),
    latest: p.playerId === board.playerId,
  }));
}

/** Compared with the board before the last change. */
export function moveOf(playerId: string, previous: BoardUpdate | null, now: 'draw' | 'waitlist'): Move {
  if (!previous) return null;
  const wasInDraw = previous.draw.some((p) => p.playerId === playerId);
  const wasWaiting = previous.waitlist.some((p) => p.playerId === playerId);
  if (!wasInDraw && !wasWaiting) return 'new';
  if (now === 'draw' && wasWaiting) return 'up';
  if (now === 'waitlist' && wasInDraw) return 'down';
  return null;
}
