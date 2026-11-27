import { Component, computed, inject } from '@angular/core';
import { actingService } from './narration';
import { SagaLab } from './saga-lab';

/** The run's numbers above the map: measured by the lab at the end, counted from the played steps until then. */
@Component({
  selector: 'deuce-metric-strip',
  template: `
    @for (m of metrics(); track m.label) {
      <div class="metric" [class.lit]="m.lit" [title]="m.hint">
        <span class="label">{{ m.label }}</span>
        <strong>{{ m.value }}</strong>
      </div>
    }
  `,
  styles: `
    :host {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(88px, 1fr));
      gap: 6px;
    }
    .metric {
      display: flex;
      flex-direction: column;
      gap: 5px;
      padding: 7px 9px;
      border: 1px solid var(--line);
      border-left: 3px solid var(--line-strong);
      border-radius: 8px;
      background: var(--surface-2);
      transition: border-color 0.3s;
    }
    .metric.lit {
      border-left-color: var(--ok);
      background: var(--surface);
    }
    .label {
      font: 600 9.5px/1.15 var(--mono);
      letter-spacing: 0.06em;
      text-transform: uppercase;
      color: var(--muted);
    }
    strong {
      font: 700 14px/1 var(--mono);
      letter-spacing: -0.01em;
    }
  `,
})
export class MetricStrip {
  private readonly lab = inject(SagaLab);

  protected readonly metrics = computed(() => {
    const played = this.lab.played();
    const m = this.lab.result()?.metrics;
    const tournament = this.lab.runType() === 'tournament';
    const ms = (v: number | undefined) => (v == null ? '—' : v < 1000 ? `${v} ms` : `${(v / 1000).toFixed(2)} s`);
    const elapsed = played.at(-1)?.sinceStartMillis;
    const services = new Set(played.map((p) => actingService(p.step))).size;
    const undos = played.filter((p) => p.step.compensation).length;
    if (tournament) {
      const board = this.lab.board();
      return [
        { label: 'All entries in', value: ms(m?.latencyMillis), hint: 'From the first entry to the last answer', lit: !!m },
        { label: 'In the draw', value: board ? `${board.draw.length} / ${board.drawSize}` : '—', hint: '', lit: false },
        { label: 'Waitlist', value: board ? `${board.waitlist.length}` : '—', hint: '', lit: false },
      ];
    }
    return [
      { label: m ? 'Latency' : 'Elapsed', value: ms(m?.latencyMillis ?? elapsed), hint: 'Until the client had its answer', lit: !!m },
      {
        label: this.lab.runType() === 'lesson' ? 'Payouts after' : 'Inconsistent for',
        value: ms(m?.inconsistencyWindowMillis),
        hint: 'How long readers could see the services disagree',
        lit: !!m,
      },
      { label: 'Steps', value: played.length ? `${m?.steps ?? played.length}` : '—', hint: '', lit: false },
      { label: 'Compensations', value: played.length ? `${m?.compensations ?? undos}` : '—', hint: '', lit: false },
      { label: 'Services', value: played.length ? `${m?.services ?? services}` : '—', hint: '', lit: false },
    ];
  });
}
