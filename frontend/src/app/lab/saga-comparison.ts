import { Component, computed, inject, signal } from '@angular/core';
import { MenuBox } from '../ui/menu-box';
import { LabApi } from './lab-api';
import { ComparisonRow, SAGAS, SCENARIOS, Scenario } from './lab-types';

/**
 * The eight sagas side by side (docs/VISUAL_DESIGN.md §5, compare screen): per scenario the median latency as an
 * HP-style bar, the inconsistency window, and red counts for runs that broke a check. Data: every finished lab run.
 */
@Component({
  selector: 'deuce-saga-comparison',
  imports: [MenuBox],
  template: `
    <deuce-menu-box title="Compare the sagas">
      <div class="bar">
        @for (s of scenarios; track s.id) {
          <button type="button" [class.on]="scenario() === s.id" (click)="scenario.set(s.id)">{{ s.label }}</button>
        }
        <button type="button" (click)="load()">↻ Refresh</button>
      </div>
      @if (error()) {
        <span class="muted">{{ error() }}</span>
      } @else {
        <table>
          <thead>
            <tr><th>Saga</th><th>Latency</th><th></th><th>Window</th><th>Undos</th><th>Outcome</th><th>Runs</th></tr>
          </thead>
          <tbody>
            @for (row of rows(); track row.name) {
              <tr [class.empty]="!row.data">
                <td>{{ row.id === 'horror-story' ? '☠ ' : '' }}{{ row.name }}</td>
                @if (row.data; as d) {
                  <td class="num">{{ ms(d.medianLatencyMillis) }}</td>
                  <td class="hp"><span [style.width.%]="(d.medianLatencyMillis / maxLatency()) * 100"></span></td>
                  <td class="num">{{ ms(d.medianInconsistencyWindowMillis) }}</td>
                  <td class="num">{{ d.medianCompensations }}</td>
                  <td>
                    {{ d.confirmed }} ✓ {{ d.failed }} ✗
                    @if (d.brokenRuns > 0) {
                      <span class="broken">{{ d.brokenRuns }} broken</span>
                    }
                  </td>
                  <td class="num">{{ d.runs }}</td>
                } @else {
                  <td colspan="6" class="muted">no run yet</td>
                }
              </tr>
            }
          </tbody>
        </table>
      }
    </deuce-menu-box>
  `,
  styles: `
    .bar {
      display: flex;
      flex-wrap: wrap;
      gap: 6px;
      margin-bottom: 8px;
    }
    button {
      font: inherit;
      font-size: 16px;
      background: var(--paper);
      color: var(--ink);
      border: 2px solid var(--ink);
      padding: 2px 6px;
      cursor: pointer;
    }
    button.on {
      background: var(--ink);
      color: var(--paper);
    }
    table {
      width: 100%;
      border-collapse: collapse;
      font-size: 18px;
    }
    th {
      text-align: left;
      opacity: 0.7;
      font-weight: normal;
    }
    td,
    th {
      padding: 2px 8px 2px 0;
    }
    .num {
      text-align: right;
      white-space: nowrap;
    }
    .hp {
      width: 30%;
    }
    .hp span {
      display: block;
      height: 10px;
      background: var(--ok);
      border: 2px solid var(--ink);
      min-width: 2px;
    }
    .broken {
      color: var(--fail);
    }
    .muted,
    tr.empty {
      opacity: 0.5;
    }
  `,
})
export class SagaComparison {
  private readonly api = inject(LabApi);
  /** The comparison is of the eight doubles variants; lessons and tournaments have no variant to compare (ADR 0019). */
  protected readonly scenarios = SCENARIOS.filter((s) => s.kind === 'doubles');
  protected readonly scenario = signal<Scenario>('PAYMENT_DECLINED');
  private readonly data = signal<ComparisonRow[]>([]);
  protected readonly error = signal<string | null>(null);

  protected readonly rows = computed(() =>
    SAGAS.map((s) => ({
      id: s.id,
      name: s.name,
      data: this.data().find((r) => r.sagaType === s.id && r.scenario === this.scenario()),
    })),
  );
  protected readonly maxLatency = computed(() =>
    Math.max(1, ...this.rows().map((r) => r.data?.medianLatencyMillis ?? 0)),
  );

  constructor() {
    void this.load();
  }

  protected async load(): Promise<void> {
    try {
      this.data.set(await this.api.comparison());
      this.error.set(null);
    } catch {
      this.error.set('The lab does not answer, so there is nothing to compare (replays still work).');
    }
  }

  protected ms(value: number): string {
    return value < 1000 ? `${value} ms` : `${(value / 1000).toFixed(1)} s`;
  }
}
