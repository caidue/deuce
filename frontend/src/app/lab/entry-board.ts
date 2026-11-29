import { Component, computed, inject } from '@angular/core';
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
  template: `
    @if (lab.board(); as board) {
      <div class="head">
        <span class="eyebrow">Entry board · {{ board.name }}</span>
        <span class="muted">served from a Redis sorted set, rewritten under the row lock</span>
      </div>
      <div class="columns">
        <section>
          <h3>Draw <span>{{ board.draw.length }} / {{ board.drawSize }}</span></h3>
          <ol>
            @for (row of draw(); track row.place) {
              <li [class.latest]="row.latest" [attr.data-move]="row.move">
                <span class="place">{{ row.place }}</span>
                <span class="name">{{ row.name }}</span>
                <span class="rating">{{ row.rating ?? '' }}</span>
                <span class="move">{{ symbol(row.move) }}</span>
              </li>
            }
          </ol>
        </section>
        <section>
          <h3>Waitlist <span>{{ board.waitlist.length }}</span></h3>
          <ol>
            @for (row of waitlist(); track row.place) {
              <li [class.latest]="row.latest" [attr.data-move]="row.move">
                <span class="place">{{ row.place }}</span>
                <span class="name">{{ row.name }}</span>
                <span class="rating">{{ row.rating }}</span>
                <span class="move">{{ symbol(row.move) }}</span>
              </li>
            } @empty {
              <li class="none">Nobody waits.</li>
            }
          </ol>
        </section>
      </div>
    } @else {
      <div class="head"><span class="eyebrow">Entry board</span></div>
      <p class="muted">The draw and the waitlist appear here as the entries come in.</p>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: 8px;
    }
    .head {
      display: flex;
      justify-content: space-between;
      gap: 12px;
      font-size: 11.5px;
    }
    .columns {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 16px;
    }
    h3 {
      display: flex;
      justify-content: space-between;
      font: 700 12px/1 var(--sans);
      margin-bottom: 6px;
    }
    h3 span {
      font: 500 11px/1 var(--mono);
      color: var(--muted);
    }
    ol {
      list-style: none;
      margin: 0;
      padding: 0;
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 3px 10px;
    }
    li {
      display: grid;
      grid-template-columns: 18px 1fr auto 12px;
      gap: 6px;
      align-items: center;
      padding: 3px 6px;
      border-radius: 6px;
      font: 500 11.5px/1.2 var(--mono);
      background: var(--surface-2);
      transition: background 0.3s;
    }
    li.latest {
      background: var(--brand);
      color: var(--on-brand);
      box-shadow: inset 0 0 0 1.25px var(--edge);
    }
    li.none {
      display: block;
      background: none;
      color: var(--muted);
    }
    .place,
    .rating {
      color: var(--muted);
    }
    [data-move='up'] .move {
      color: var(--ok);
    }
    [data-move='down'] .move {
      color: var(--undo);
    }
    [data-move='new'] .move {
      color: var(--sync);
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
