import { Component, computed, inject, signal } from '@angular/core';
import { MenuBox } from '../ui/menu-box';
import { RunRecording, SCENARIOS, SagaType, Scenario, ScenarioKind, saga, scenarioKind, switches } from './lab-types';
import { SagaCube } from './saga-cube';
import { SagaLab } from './saga-lab';

/** Scenario picker, saga switch, start, and replay of a recorded run (file or one of the bundled replays). */
@Component({
  selector: 'deuce-lab-controls',
  imports: [MenuBox, SagaCube],
  template: `
    <deuce-menu-box title="Lab">
      @for (group of groups; track group.kind) {
        <fieldset>
          <legend>{{ group.legend }}</legend>
          @for (s of group.scenarios; track s.id) {
            <label>
              <input type="radio" name="scenario" [checked]="scenario() === s.id" (change)="scenario.set(s.id)" />
              {{ s.label }}
            </label>
          }
        </fieldset>
      }
      <fieldset>
        <legend>Saga</legend>
        @switch (kind()) {
          @case ('doubles') {
            <deuce-saga-cube [selected]="sagaType()" (selectedChange)="sagaType.set($event)" />
            <span class="muted">{{ current().name }}: {{ switches(current()) }}</span>
          }
          @case ('lesson') {
            <span class="muted">The lesson saga (ADR 0018): orchestrated on Temporal, sync. The charge is the pivot;
              the payouts after it are only retried, never undone.</span>
          }
          @case ('tournament') {
            <span class="muted">No saga: one lock per tournament decides the entries, Redis serves the board
              (ADR 0017).</span>
          }
        }
      </fieldset>
      <button type="button" (click)="start()" [disabled]="lab.busy()">▶ START</button>
      <fieldset>
        <legend>Replay</legend>
        <label class="file">
          Open recording…
          <input type="file" accept="application/json" (change)="open($event)" />
        </label>
        @for (r of replays; track r.file) {
          <button type="button" class="link" (click)="bundled(r.file)">▶ {{ r.label }}</button>
        }
      </fieldset>
    </deuce-menu-box>
  `,
  styles: `
    fieldset {
      border: 0;
      margin: 0 0 8px;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: 4px;
    }
    .muted {
      opacity: 0.55;
      font-size: 16px;
    }
    legend {
      opacity: 0.7;
      margin-bottom: 4px;
    }
    button {
      font: inherit;
      background: var(--ink);
      color: var(--paper);
      border: 2px solid var(--ink);
      padding: 4px 8px;
      cursor: pointer;
    }
    button:disabled {
      opacity: 0.5;
      cursor: wait;
    }
    button.link {
      background: none;
      color: var(--ink);
      border: 0;
      padding: 0;
      text-align: left;
    }
    .file input {
      display: block;
      font-size: 14px;
    }
  `,
})
export class LabControls {
  protected readonly lab = inject(SagaLab);
  protected readonly switches = switches;
  protected readonly scenario = signal<Scenario>('PAYMENT_DECLINED');
  protected readonly sagaType = signal<SagaType>('epic');
  protected readonly current = computed(() => saga(this.sagaType()));
  protected readonly kind = computed<ScenarioKind>(() => scenarioKind(this.scenario()));
  protected readonly groups = (
    [
      { kind: 'doubles', legend: 'Doubles booking' },
      { kind: 'lesson', legend: 'Coach lesson' },
      { kind: 'tournament', legend: 'Tournament' },
    ] as const
  ).map((g) => ({ ...g, scenarios: SCENARIOS.filter((s) => s.kind === g.kind) }));
  /** Recorded with the lab against the real services; replays need no backend. */
  protected readonly replays = [
    { file: 'payment-declined-epic.json', label: 'Payment declined, Epic' },
    { file: 'payment-declined-anthology.json', label: 'Payment declined, Anthology' },
    { file: 'bank-cut-off-epic.json', label: 'Bank cut off, Epic' },
    { file: 'lesson-coach-unreachable.json', label: 'Lesson, coach unreachable' },
    { file: 'lesson-cancelled.json', label: 'Lesson cancelled in time' },
    { file: 'cup-entries.json', label: 'Cup: 16 enter a draw of 8' },
  ];

  protected start(): void {
    const kind = this.kind();
    void this.lab.start(this.scenario(), kind === 'doubles' ? this.sagaType() : kind);
  }

  protected async open(event: Event): Promise<void> {
    const file = (event.target as HTMLInputElement).files?.[0];
    if (file) this.lab.replay(JSON.parse(await file.text()) as RunRecording);
  }

  protected async bundled(file: string): Promise<void> {
    const response = await fetch(`replays/${file}`);
    this.lab.replay((await response.json()) as RunRecording);
  }
}
