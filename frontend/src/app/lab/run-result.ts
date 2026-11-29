import { Component, computed, inject } from '@angular/core';
import { Icon } from '../ui/icons';
import { MetricStrip } from './metric-strip';
import { SagaLab } from './saga-lab';

const OUTCOMES: Record<string, { text: string; tone: string }> = {
  CONFIRMED: { text: 'Booked', tone: 'ok' },
  FAILED: { text: 'Not booked', tone: 'fail' },
  CANCELLED: { text: 'Rained off', tone: 'undo' },
  SETTLED: { text: 'Lesson settled', tone: 'ok' },
  REFUNDED: { text: 'Refunded', tone: 'undo' },
  DRAWN: { text: 'Draw made', tone: 'ok' },
};

/** How the last run ended and what the lab checked afterwards: the invariants across all services. */
@Component({
  selector: 'deuce-run-result',
  imports: [Icon, MetricStrip],
  template: `
    <div class="meta">
      <span class="eyebrow">Result</span>
      @if (outcome(); as o) {
        <span class="tag" [attr.data-tone]="o.tone">{{ o.text }}</span>
      }
    </div>
    <deuce-metric-strip />
    @if (lab.result(); as run) {
      @if (run.failureReason) {
        <p class="reason">Reason: <code>{{ run.failureReason.toLowerCase().replaceAll('_', ' ') }}</code></p>
      }
      <div class="eyebrow">Invariants checked across services</div>
      <ul>
        @for (check of run.invariants; track check.name) {
          <li [class.broken]="!check.holds" [title]="check.detail">
            <span class="box" [attr.data-tone]="check.holds ? 'ok' : 'fail'">
              <deuce-icon [name]="check.holds ? 'check' : 'x'" [size]="11" />
            </span>
            <span class="name">{{ check.name }}</span>
            <span class="detail">{{ check.detail }}</span>
          </li>
        }
      </ul>
      <p class="verdict" [attr.data-tone]="allHold() ? 'ok' : 'fail'">
        <deuce-icon [name]="allHold() ? 'shield' : 'alert'" [size]="15" />
        {{ allHold() ? 'Every invariant holds: money, quota and court agree.' : 'An invariant is broken: the services disagree.' }}
      </p>
    } @else if (lab.playing()) {
      <p class="wait"><span class="dots"><i></i><i></i><i></i></span> The lab checks the invariants once the saga has settled.</p>
    } @else {
      <p class="wait">After every run the lab checks that money, quota and court agree across all services: no double
        charge, nothing kept for a failed booking, no orphaned hold.</p>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: 9px;
      padding: 14px 16px 16px;
    }
    .meta {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }
    .reason {
      font-size: 12.5px;
      color: var(--ink-2);
    }
    ul {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: 7px;
    }
    li {
      display: grid;
      grid-template-columns: 18px 1fr;
      column-gap: 9px;
      font-size: 13px;
      line-height: 1.3;
    }
    .box {
      grid-row: span 2;
      width: 18px;
      height: 18px;
      border-radius: 5px;
      border: 1.25px solid var(--edge);
      background: var(--c-soft);
      color: var(--c-ink);
      display: grid;
      place-items: center;
      --icon-stroke: 3;
    }
    .name {
      font-weight: 600;
    }
    .detail {
      font: 11px/1.3 var(--mono);
      color: var(--muted);
    }
    .verdict {
      display: flex;
      gap: 8px;
      align-items: center;
      padding: 8px 10px;
      border-radius: 9px;
      background: var(--c-soft);
      color: var(--c-ink);
      font-size: 12.5px;
      font-weight: 600;
    }
    .wait {
      font-size: 12.5px;
      color: var(--muted);
      line-height: 1.5;
    }
    .dots {
      display: inline-flex;
      gap: 3px;
      margin-right: 4px;
    }
    .dots i {
      width: 5px;
      height: 5px;
      border-radius: 50%;
      background: var(--ink-2);
      animation: blink 1s ease-in-out infinite;
    }
    .dots i:nth-child(2) {
      animation-delay: 0.15s;
    }
    .dots i:nth-child(3) {
      animation-delay: 0.3s;
    }
    @keyframes blink {
      50% {
        opacity: 0.2;
      }
    }
  `,
})
export class RunResult {
  protected readonly lab = inject(SagaLab);
  protected readonly outcome = computed(() => {
    const run = this.lab.result();
    if (!run) return null;
    if (run.status === 'ABORTED') return { text: 'Aborted', tone: 'fail' };
    if (run.sagaType === 'lesson' && run.outcome === 'FAILED') return { text: 'No lesson', tone: 'undo' };
    return OUTCOMES[run.outcome ?? 'FAILED'];
  });
  protected readonly allHold = computed(() => (this.lab.result()?.invariants ?? []).every((i) => i.holds));
}
