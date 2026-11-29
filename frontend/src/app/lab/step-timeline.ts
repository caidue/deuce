import { Component, ElementRef, afterRenderEffect, computed, inject } from '@angular/core';
import { Icon, IconName } from '../ui/icons';
import { stepLabel, stepTone } from './narration';
import { SagaLab } from './saga-lab';

const ICON: Record<string, IconName> = { forward: 'check', rejected: 'x', compensation: 'undo', pivot: 'diamond' };
const TONE: Record<string, string> = { forward: 'ok', rejected: 'fail', compensation: 'undo', pivot: 'pivot' };

/** The followed saga's steps in the order they happened, with the real time since the first one. Click one to read it. */
@Component({
  selector: 'deuce-step-timeline',
  imports: [Icon],
  template: `
    <div class="head">
      <span class="eyebrow">Saga steps @if (steps().length) { · {{ steps().length }} }</span>
      <div class="key">
        <span data-tone="ok"><i></i>forward</span>
        <span data-tone="undo"><i></i>compensation</span>
        <span data-tone="fail"><i></i>rejected</span>
        <span data-tone="pivot"><i></i>pivot</span>
      </div>
    </div>
    @if (steps().length) {
      <ol class="track">
        @for (s of steps(); track s.id; let i = $index) {
          <li [attr.data-tone]="s.tone" [class.current]="s.id === currentId()">
            <button type="button" (click)="focus(s.id)" [attr.aria-current]="s.id === currentId() ? 'step' : null"
                    [title]="s.label + ' · ' + s.service">
              <span class="dot">
                @if (s.id === currentId()) {
                  <deuce-icon [name]="s.icon" [size]="12" />
                } @else {
                  {{ i + 1 }}
                }
              </span>
              <span class="label">{{ s.label }}</span>
              <span class="time">+{{ s.time }}</span>
            </button>
          </li>
        }
      </ol>
    } @else {
      <p class="empty">The steps appear here as the saga runs, in the order they happened across the services.</p>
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
      align-items: center;
      gap: 12px;
    }
    .key {
      display: flex;
      gap: 12px;
      font: 500 10.5px/1 var(--mono);
      color: var(--muted);
    }
    .key span {
      display: inline-flex;
      align-items: center;
      gap: 5px;
    }
    .key i {
      width: 8px;
      height: 8px;
      border-radius: 50%;
      background: var(--c);
    }
    .track {
      list-style: none;
      margin: 0;
      padding: 2px 2px 6px;
      display: flex;
      isolation: isolate;
      overflow-x: auto;
      scroll-behavior: smooth;
      scrollbar-width: thin;
    }
    li {
      position: relative;
      flex: 1 0 72px;
      max-width: 120px;
    }
    li::before {
      content: '';
      position: absolute;
      z-index: 0;
      top: 12px;
      left: -50%;
      right: 50%;
      height: 2px;
      background: var(--ink);
      opacity: 0.8;
    }
    li:first-child::before {
      display: none;
    }
    button {
      width: 100%;
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 5px;
      padding: 0 4px;
      border: 0;
      background: none;
      cursor: pointer;
      animation: enter 0.35s ease backwards;
    }
    .dot {
      position: relative;
      z-index: 2;
      width: 26px;
      height: 26px;
      border-radius: 50%;
      display: grid;
      place-items: center;
      border: 1.5px solid var(--edge);
      background: var(--c-soft);
      color: var(--c-ink);
      font: 700 11px/1 var(--mono);
      transition:
        transform 0.2s,
        box-shadow 0.2s;
      --icon-stroke: 2.6;
    }
    button:hover .dot {
      transform: translateY(-2px);
      box-shadow: var(--lift);
    }
    li.current .dot {
      background: var(--c);
      color: var(--on-c);
      transform: scale(1.12);
      box-shadow: 0 0 0 4px color-mix(in srgb, var(--c) 22%, transparent);
    }
    li[data-tone='pivot'] .dot {
      border-radius: 6px;
      rotate: 45deg;
    }
    li[data-tone='pivot'] .dot > * {
      rotate: -45deg;
    }
    .label {
      font: 600 11px/1.2 var(--sans);
      text-align: center;
      color: var(--ink-2);
    }
    li.current .label {
      color: var(--ink);
      font-weight: 750;
    }
    .time {
      font: 500 10px/1 var(--mono);
      color: var(--muted);
    }
    .empty {
      font-size: 12.5px;
      color: var(--muted);
      padding: 4px 0 6px;
    }
    @keyframes enter {
      from {
        opacity: 0;
        transform: translateX(-6px);
      }
    }
  `,
})
export class StepTimeline {
  private readonly lab = inject(SagaLab);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  protected readonly steps = computed(() =>
    this.lab.played().map((p) => {
      const tone = stepTone(p.step);
      return {
        id: p.step.stepId,
        label: stepLabel(p.step),
        service: p.step.service,
        time: p.sinceStartMillis < 1000 ? `${p.sinceStartMillis} ms` : `${(p.sinceStartMillis / 1000).toFixed(2)} s`,
        tone: TONE[tone],
        icon: ICON[tone],
      };
    }),
  );
  protected readonly currentId = computed(() => this.lab.current()?.step.stepId ?? null);

  constructor() {
    // Keep the newest step in view while a long saga plays, once it is rendered.
    afterRenderEffect(() => {
      const count = this.steps().length;
      if (!count || this.lab.focused()) return;
      const track = this.host.nativeElement.querySelector('.track');
      track?.scrollTo?.({ left: track.scrollWidth });
    });
  }

  protected focus(id: string): void {
    this.lab.focused.set(id === this.lab.played().at(-1)?.step.stepId ? null : id);
  }
}
