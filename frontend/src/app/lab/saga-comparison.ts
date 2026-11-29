import { Component, computed, inject, signal } from '@angular/core';
import { Icon } from '../ui/icons';
import { LabApi } from './lab-api';
import { ComparisonRow, SAGAS, SCENARIOS, SagaType, Scenario } from './lab-types';
import { SagaLab } from './saga-lab';

/**
 * The eight sagas side by side, from every finished lab run (GET /lab/comparison): per scenario the median latency,
 * how long the services disagreed, the compensations, and how many runs broke an invariant.
 */
@Component({
  selector: 'deuce-saga-comparison',
  imports: [Icon],
  template: `
    <header>
      <div>
        <div class="eyebrow">Measured on the real services, not claimed</div>
        <h2>Compare the eight sagas</h2>
        <p>Every finished lab run is aggregated per saga and scenario: the median time until the client had its answer,
          how long readers could see the services disagree, and whether any run broke an invariant.</p>
      </div>
      <button type="button" class="btn small" (click)="load()"><deuce-icon name="refresh" [size]="14" /> Refresh</button>
    </header>

    <div class="scenarios" role="radiogroup" aria-label="Scenario">
      @for (s of scenarios; track s.id) {
        <button type="button" role="radio" [attr.aria-checked]="scenario() === s.id" (click)="scenario.set(s.id)">{{ s.label }}</button>
      }
    </div>

    @if (error()) {
      <p class="note"><deuce-icon name="info" [size]="15" /> {{ error() }}</p>
    } @else {
      <div class="table" role="table">
        <div class="row head" role="row">
          <span role="columnheader">Saga</span>
          <span role="columnheader">Median latency</span>
          <span role="columnheader">Inconsistent for</span>
          <span role="columnheader" class="num">Undos</span>
          <span role="columnheader" title="A declined payment should end not booked: the invariants say whether it ended cleanly">Outcomes</span>
          <span role="columnheader" class="num">Runs</span>
        </div>
        @for (row of rows(); track row.id) {
          <div class="row" role="row" [class.empty]="!row.data">
            <span class="saga" role="cell">
              <strong>{{ row.name }}</strong>
              <span class="switches">
                <i [class.on]="row.sync">{{ row.sync ? 'sync' : 'async' }}</i>
                <i [class.on]="row.atomic">{{ row.atomic ? 'atomic' : 'eventual' }}</i>
                <i [class.on]="row.orchestrated">{{ row.orchestrated ? 'orch.' : 'choreo.' }}</i>
              </span>
            </span>
            @if (row.data; as d) {
              <span class="bar" role="cell" data-tone="sync">
                <b [style.width.%]="(d.medianLatencyMillis / maxLatency()) * 100"></b><em>{{ ms(d.medianLatencyMillis) }}</em>
              </span>
              <span class="bar" role="cell" data-tone="async">
                <b [style.width.%]="(d.medianInconsistencyWindowMillis / maxWindow()) * 100"></b><em>{{ ms(d.medianInconsistencyWindowMillis) }}</em>
              </span>
              <span class="num" role="cell">{{ d.medianCompensations }}</span>
              <span class="outcomes" role="cell">
                <span data-tone="ok">{{ d.confirmed }} booked</span>
                <span data-tone="neutral">{{ d.failed }} not booked</span>
                @if (d.brokenRuns > 0) {
                  <span class="tag" data-tone="fail">{{ d.brokenRuns }} broke an invariant</span>
                }
              </span>
              <span class="num" role="cell">{{ d.runs }}</span>
            } @else {
              <span class="none" role="cell">
                No run yet.
                <button type="button" class="link" [disabled]="lab.playing()" (click)="tryIt(row.id)">Set it up in the lab →</button>
              </span>
            }
          </div>
        }
      </div>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: 16px;
      padding: 22px 24px 24px;
    }
    header {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 24px;
    }
    h2 {
      font-size: 22px;
      font-weight: 750;
      letter-spacing: -0.02em;
      margin: 4px 0 6px;
    }
    header p {
      max-width: 75ch;
      color: var(--ink-2);
      font-size: 13.5px;
    }
    .scenarios {
      display: flex;
      flex-wrap: wrap;
      gap: 6px;
    }
    .scenarios button {
      padding: 6px 11px;
      border-radius: 999px;
      border: 1.25px solid var(--line-strong);
      background: var(--surface);
      font: 600 12px/1 var(--sans);
      cursor: pointer;
    }
    .scenarios button:hover {
      border-color: var(--edge);
    }
    .scenarios button[aria-checked='true'] {
      background: var(--ink);
      border-color: var(--edge);
      color: var(--surface);
    }
    .table {
      display: flex;
      flex-direction: column;
      border: 1px solid var(--line);
      border-radius: 12px;
      overflow: hidden;
    }
    .row {
      display: grid;
      grid-template-columns: minmax(190px, 1.3fr) 1.4fr 1.4fr 60px minmax(200px, 1.4fr) 50px;
      align-items: center;
      gap: 16px;
      padding: 10px 16px;
      border-top: 1px solid var(--line);
      background: var(--surface);
    }
    .row.head {
      border-top: 0;
      background: var(--surface-2);
      font: 600 10.5px/1 var(--mono);
      letter-spacing: 0.06em;
      text-transform: uppercase;
      color: var(--muted);
    }
    .row.empty {
      background: repeating-linear-gradient(-45deg, var(--surface), var(--surface) 8px, var(--surface-2) 8px, var(--surface-2) 16px);
    }
    .saga {
      display: flex;
      flex-direction: column;
      gap: 4px;
    }
    .saga strong {
      font-size: 14px;
    }
    .switches {
      display: flex;
      gap: 4px;
    }
    .switches i {
      font: 500 10px/1 var(--mono);
      font-style: normal;
      padding: 2px 5px;
      border-radius: 4px;
      background: var(--neutral-soft);
      color: var(--ink-2);
    }
    .bar {
      position: relative;
      display: flex;
      align-items: center;
      gap: 8px;
      height: 22px;
    }
    .bar b {
      display: block;
      height: 14px;
      min-width: 3px;
      border-radius: 4px;
      background: var(--c-soft);
      border: 1.25px solid var(--c);
      transition: width 0.6s cubic-bezier(0.2, 0.8, 0.3, 1);
    }
    .bar em {
      font: 600 12px/1 var(--mono);
      font-style: normal;
      white-space: nowrap;
    }
    .num {
      text-align: right;
      font: 600 12.5px/1 var(--mono);
    }
    .outcomes {
      display: flex;
      flex-wrap: wrap;
      gap: 6px;
      font: 500 12px/1.2 var(--mono);
    }
    .outcomes > span:not(.tag) {
      color: var(--c-ink);
    }
    .none {
      grid-column: 2 / -1;
      font-size: 12.5px;
      color: var(--muted);
    }
    .link {
      border: 0;
      background: none;
      padding: 0 0 0 6px;
      color: var(--sync-ink);
      font-weight: 600;
      cursor: pointer;
    }
    .link:hover {
      text-decoration: underline;
    }
    .note {
      display: flex;
      gap: 8px;
      align-items: center;
      padding: 12px 14px;
      border-radius: 10px;
      background: var(--surface-2);
      color: var(--ink-2);
      font-size: 13px;
    }
  `,
})
export class SagaComparison {
  private readonly api = inject(LabApi);
  protected readonly lab = inject(SagaLab);
  /** The comparison is of the eight doubles variants; lessons and tournaments have no variant to compare (ADR 0019). */
  protected readonly scenarios = SCENARIOS.filter((s) => s.kind === 'doubles');
  protected readonly scenario = signal<Scenario>('PAYMENT_DECLINED');
  private readonly data = signal<ComparisonRow[]>([]);
  protected readonly error = signal<string | null>(null);

  protected readonly rows = computed(() =>
    SAGAS.map((s) => ({
      ...s,
      data: this.data().find((r) => r.sagaType === s.id && r.scenario === this.scenario()),
    })),
  );
  protected readonly maxLatency = computed(() => Math.max(1, ...this.rows().map((r) => r.data?.medianLatencyMillis ?? 0)));
  protected readonly maxWindow = computed(() =>
    Math.max(1, ...this.rows().map((r) => r.data?.medianInconsistencyWindowMillis ?? 0)),
  );

  constructor() {
    void this.load();
  }

  protected async load(): Promise<void> {
    try {
      this.data.set(await this.api.comparison());
      this.error.set(null);
    } catch {
      this.error.set('lab-service does not answer, so there is nothing to compare yet. Recorded runs still play above.');
    }
  }

  protected tryIt(saga: SagaType): void {
    this.lab.select(this.scenario(), saga);
    document.getElementById('lab')?.scrollIntoView({ behavior: 'smooth' });
  }

  protected ms(value: number): string {
    return value < 1000 ? `${value} ms` : `${(value / 1000).toFixed(1)} s`;
  }
}
