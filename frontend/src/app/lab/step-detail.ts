import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { Icon } from '../ui/icons';
import { SAGA_NOTES, saga, scenarioKind, switches } from './lab-types';
import { TONE_TAGS, actingService, changesOf, ideaFor, narrate, narrateBoard, playerName, stepLabel, stepTone } from './narration';
import { SagaCube } from './saga-cube';
import { SagaLab } from './saga-lab';

type Tab = 'step' | 'saga';

const TONE: Record<string, string> = { forward: 'ok', rejected: 'fail', compensation: 'undo', pivot: 'pivot' };

/**
 * The side panel that explains: the step on the map (what happened, the idea behind it, what changed), or the saga
 * itself with its cube. A run switches it to the step; the tabs switch back.
 */
@Component({
  selector: 'deuce-step-detail',
  imports: [Icon, SagaCube],
  template: `
    <div class="tabs seg" role="tablist">
      <button type="button" role="tab" [attr.aria-selected]="tab() === 'step'" (click)="tab.set('step')">This step</button>
      <button type="button" role="tab" [attr.aria-selected]="tab() === 'saga'" (click)="tab.set('saga')">{{ kind() === 'doubles' ? 'The saga' : kind() === 'lesson' ? 'The lesson saga' : 'No saga' }}</button>
    </div>

    @if (tab() === 'step') {
      @if (view(); as v) {
        <div class="meta">
          <span class="eyebrow">{{ v.counter }}</span>
          <span class="tag" [attr.data-tone]="v.tone">{{ v.tag }}</span>
        </div>
        <h2>{{ v.title }}</h2>
        @if (v.service) {
          <div class="service"><deuce-icon name="server" [size]="13" /> {{ v.service }} <span>{{ v.time }}</span></div>
        }
        <p class="text">{{ v.text }}</p>
        @if (v.idea; as idea) {
          <div class="idea">
            <span class="bulb"><deuce-icon name="bulb" [size]="15" /></span>
            <div>
              <div class="eyebrow">Key idea</div>
              <strong>{{ idea.title }}</strong>
              <p>{{ idea.text }}</p>
            </div>
          </div>
        }
        @if (v.changes.length) {
          <div class="eyebrow">What changed</div>
          <ul class="changes">
            @for (c of v.changes; track $index) {
              <li [attr.data-sign]="c.sign"><span>{{ c.sign }}</span>{{ c.text }}</li>
            }
          </ul>
        }
        @if (lab.played().length > 1) {
          <div class="nav">
            <button type="button" class="btn small" [disabled]="index() <= 0" (click)="go(-1)">← Back</button>
            @if (lab.focused()) {
              <button type="button" class="btn small" (click)="lab.focused.set(null)">Follow latest</button>
            }
            <button type="button" class="btn small" [disabled]="index() >= lab.played().length - 1" (click)="go(1)">Next →</button>
          </div>
        }
      } @else {
        <div class="empty">
          <deuce-icon name="pulse" [size]="22" />
          <h2>Nothing has run yet</h2>
          <p>Press <strong>Run live</strong> to send this scenario through the real services, or watch a recorded run.
            Every step appears here as it happens, with the idea behind it.</p>
          <ol>
            <li><span>1</span> Choose a scenario on the left</li>
            <li><span>2</span> Set the three saga switches</li>
            <li><span>3</span> Run it, then step through it here</li>
          </ol>
        </div>
      }
    } @else {
      @if (kind() === 'doubles') {
        <div class="meta">
          <span class="eyebrow">Pattern</span>
          <span class="tag" data-tone="sync">{{ switches(current()) }}</span>
        </div>
        <h2>{{ current().name }}</h2>
        <p class="text">{{ notes().summary }}</p>
        <div class="idea">
          <span class="bulb"><deuce-icon name="bulb" [size]="15" /></span>
          <div>
            <div class="eyebrow">Trade-off</div>
            <p>{{ notes().tradeOff }}</p>
          </div>
        </div>
        <div class="eyebrow">All eight sagas · click a corner</div>
        <deuce-saga-cube [selected]="lab.sagaType()" [disabled]="lab.playing()"
                         (selectedChange)="lab.select(lab.scenario(), $event)" />
      } @else if (kind() === 'lesson') {
        <div class="meta"><span class="eyebrow">Pattern</span><span class="tag" data-tone="sync">orchestrated · pivot</span></div>
        <h2>The lesson saga</h2>
        <p class="text">coaching-service runs each lesson as a Temporal workflow. It reserves the coach, holds and
          confirms the court, then charges the student. That charge is the <strong>pivot</strong>: until it succeeds,
          every step can be compensated; after it, the payouts to club and coach are retried until they go through,
          and nothing is undone.</p>
        <div class="idea">
          <span class="bulb"><deuce-icon name="bulb" [size]="15" /></span>
          <div>
            <div class="eyebrow">Why a pivot</div>
            <p>Money that reached a coach cannot be taken back reliably. Placing the charge last among the
              undoable steps keeps every failure cheap to repair.</p>
          </div>
        </div>
      } @else {
        <div class="meta"><span class="eyebrow">Concurrency</span><span class="tag" data-tone="sync">row lock · CQRS</span></div>
        <h2>No saga needed</h2>
        <p class="text">Entering a tournament touches one service. tournament-service takes a Postgres row lock per
          tournament, so entries that arrive together are decided one after another, best rating first. The
          board readers see is a Redis sorted set, rewritten under the same lock.</p>
        <div class="idea">
          <span class="bulb"><deuce-icon name="bulb" [size]="15" /></span>
          <div>
            <div class="eyebrow">The point</div>
            <p>A saga is for work that spans services. Inside one service a transaction is simpler and stronger.</p>
          </div>
        </div>
      }
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: 10px;
      padding: 14px 16px 16px;
    }
    .tabs {
      align-self: stretch;
      margin-bottom: 4px;
    }
    .tabs button {
      flex: 1;
    }
    .meta {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 8px;
    }
    h2 {
      font-size: 19px;
      line-height: 1.2;
      font-weight: 750;
      letter-spacing: -0.015em;
    }
    .service {
      display: flex;
      align-items: center;
      gap: 6px;
      font: 600 11.5px/1 var(--mono);
      color: var(--ink-2);
    }
    .service span {
      margin-left: auto;
      font-weight: 500;
      color: var(--muted);
    }
    .text {
      font-size: 13.5px;
      line-height: 1.55;
      color: var(--ink-2);
    }
    .idea {
      display: flex;
      gap: 10px;
      padding: 10px 12px;
      border-radius: 10px;
      background: var(--undo-soft);
      border: 1px solid color-mix(in srgb, var(--undo) 28%, transparent);
    }
    .idea strong {
      display: block;
      font-size: 13px;
      margin: 2px 0 3px;
    }
    .idea p {
      font-size: 12.5px;
      line-height: 1.5;
      color: var(--ink-2);
    }
    .bulb {
      flex: none;
      width: 26px;
      height: 26px;
      border-radius: 7px;
      display: grid;
      place-items: center;
      border: 1.25px solid var(--edge);
      background: var(--surface);
    }
    .changes {
      list-style: none;
      margin: -4px 0 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: 4px;
      font: 500 12px/1.35 var(--mono);
    }
    .changes li {
      display: flex;
      gap: 8px;
    }
    .changes span {
      flex: none;
      width: 16px;
      height: 16px;
      border-radius: 4px;
      display: grid;
      place-items: center;
      font-weight: 700;
      background: var(--ok-soft);
      color: var(--ok-ink);
    }
    .changes [data-sign='−'] span {
      background: var(--undo-soft);
      color: var(--undo-ink);
    }
    .changes [data-sign='!'] span {
      background: var(--fail-soft);
      color: var(--fail-ink);
    }
    .nav {
      display: flex;
      justify-content: space-between;
      gap: 8px;
      margin-top: 4px;
    }
    .empty {
      display: flex;
      flex-direction: column;
      gap: 8px;
      padding: 6px 0 2px;
      color: var(--ink-2);
    }
    .empty p {
      font-size: 13px;
    }
    .empty ol {
      list-style: none;
      margin: 4px 0 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: 6px;
      font-size: 12.5px;
    }
    .empty li {
      display: flex;
      align-items: center;
      gap: 8px;
    }
    .empty li span {
      width: 20px;
      height: 20px;
      border-radius: 50%;
      border: 1.25px solid var(--edge);
      background: var(--brand);
      color: var(--on-brand);
      display: grid;
      place-items: center;
      font: 700 10.5px/1 var(--mono);
    }
  `,
})
export class StepDetail {
  protected readonly lab = inject(SagaLab);
  protected readonly switches = switches;
  protected readonly tab = signal<Tab>('saga');
  protected readonly kind = computed(() => scenarioKind(this.lab.scenario()));
  protected readonly current = computed(() => saga(this.lab.sagaType()));
  protected readonly notes = computed(() => SAGA_NOTES[this.current().id]);
  protected readonly index = computed(() => {
    const now = this.lab.current();
    return now ? this.lab.played().findIndex((p) => p.step.stepId === now.step.stepId) : -1;
  });

  protected readonly view = computed(() => {
    const played = this.lab.current();
    const board = this.lab.board();
    if (!played && board) {
      return {
        counter: 'Entry board',
        tag: board.change.replaceAll('_', ' ').toLowerCase(),
        tone: board.change === 'WITHDRAWN' ? 'undo' : board.change === 'WAITLISTED' ? 'async' : 'ok',
        title: board.change === 'OPEN' ? board.name : playerName(board.playerId),
        service: 'tournament-service',
        time: '',
        text: narrateBoard(board),
        idea: {
          title: 'Decided under one lock',
          text: 'Each entry waits for the tournament’s row lock, so the draw is the same whatever order the entries arrive in.',
        },
        changes: [],
      };
    }
    if (!played) return null;
    const { step } = played;
    const tone = stepTone(step);
    const first = this.lab.played()[0]?.step.stepId === step.stepId;
    return {
      counter: `Step ${this.index() + 1} of ${this.lab.played().length}`,
      tag: TONE_TAGS[tone],
      tone: TONE[tone],
      title: stepLabel(step),
      service: actingService(step),
      time: `+${played.sinceStartMillis} ms`,
      text: narrate(step),
      idea: ideaFor(step, played.sagaType, first),
      changes: changesOf(step),
    };
  });

  /** Changes only when a run starts or the map is cleared, so a tab picked during a run stays picked. */
  private readonly hasSteps = computed(() => this.lab.played().length > 0 || this.lab.board() !== null);

  constructor() {
    // A run that starts playing brings the step to the front; a fresh pick shows the saga again.
    effect(() => {
      const steps = this.hasSteps();
      untracked(() => this.tab.set(steps ? 'step' : 'saga'));
    });
  }

  protected go(delta: number): void {
    const steps = this.lab.played();
    const next = steps[Math.min(steps.length - 1, Math.max(0, this.index() + delta))];
    if (next) this.lab.focused.set(next.step.stepId === steps.at(-1)?.step.stepId ? null : next.step.stepId);
  }
}
