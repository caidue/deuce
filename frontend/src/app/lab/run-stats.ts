import { Component, computed, inject } from '@angular/core';
import { MenuBox } from '../ui/menu-box';
import { SagaLab } from './saga-lab';

/** The measured result of the last run (docs/PLAN.md §5) and its invariants. */
@Component({
  selector: 'deuce-run-stats',
  imports: [MenuBox],
  template: `
    <deuce-menu-box title="Stats">
      @if (lab.result(); as run) {
        <div class="outcome" [class.fail]="run.outcome === 'FAILED' || run.outcome === 'CANCELLED' || !run.outcome">
          {{ run.sagaType.toUpperCase() }}: {{ run.outcome ?? run.status }}
          @if (run.failureReason) {
            <span class="muted">({{ run.failureReason }})</span>
          }
        </div>
        @if (run.metrics && run.sagaType === 'tournament') {
          <dl>
            <dt>All entries answered in</dt>
            <dd>{{ run.metrics.latencyMillis }} ms</dd>
          </dl>
        } @else if (run.metrics; as m) {
          <dl>
            <dt>Latency</dt>
            <dd>{{ m.latencyMillis }} ms</dd>
            <dt>{{ run.sagaType === 'lesson' ? 'Payouts after' : 'Inconsistent for' }}</dt>
            <dd>{{ m.inconsistencyWindowMillis }} ms</dd>
            <dt>Steps / undos</dt>
            <dd>{{ m.steps }} / {{ m.compensations }}</dd>
            <dt>Services</dt>
            <dd>{{ m.services }}</dd>
          </dl>
        }
        @for (check of run.invariants; track check.name) {
          <div class="check" [class.fail]="!check.holds" [title]="check.detail">
            {{ check.holds ? '✓' : '✗' }} {{ check.name }}
          </div>
        }
      } @else {
        <span class="muted">{{ waiting() }}</span>
      }
    </deuce-menu-box>
  `,
  styles: `
    dl {
      display: grid;
      grid-template-columns: auto 1fr;
      gap: 2px 12px;
      margin: 8px 0;
      font-size: 20px;
    }
    dd {
      margin: 0;
      text-align: right;
    }
    .check {
      font-size: 18px;
      color: var(--ok);
    }
    .fail {
      color: var(--fail);
    }
    .muted {
      opacity: 0.6;
    }
  `,
})
export class RunStats {
  protected readonly lab = inject(SagaLab);
  protected readonly waiting = computed(() =>
    this.lab.busy() ? `Run ${this.lab.run()?.status.toLowerCase()}…` : 'No finished run yet.',
  );
}
