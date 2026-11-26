import { Component, inject, signal } from '@angular/core';
import { MenuBox } from '../ui/menu-box';
import { RunRecording, SAGAS, SCENARIOS, SagaType, Scenario, switches } from './lab-types';
import { SagaLab } from './saga-lab';

/** Scenario picker, saga switch, start, and replay of a recorded run (file or one of the bundled replays). */
@Component({
  selector: 'deuce-lab-controls',
  imports: [MenuBox],
  template: `
    <deuce-menu-box title="Lab">
      <fieldset>
        <legend>Scenario</legend>
        @for (s of scenarios; track s.id) {
          <label>
            <input type="radio" name="scenario" [checked]="scenario() === s.id" (change)="scenario.set(s.id)" />
            {{ s.label }}
          </label>
        }
      </fieldset>
      <fieldset>
        <legend>Saga</legend>
        @for (s of sagas; track s.id) {
          <label [title]="switches(s)">
            <input type="radio" name="saga" [checked]="sagaType() === s.id" (change)="sagaType.set(s.id)" />
            {{ s.name }} <span class="muted">{{ switches(s) }}</span>
          </label>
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
  protected readonly scenarios = SCENARIOS;
  protected readonly sagas = SAGAS.filter((s) => s.implemented);
  protected readonly switches = switches;
  protected readonly scenario = signal<Scenario>('PAYMENT_DECLINED');
  protected readonly sagaType = signal<SagaType>('epic');
  /** Recorded with the lab against the real services; replays need no backend. */
  protected readonly replays = [
    { file: 'payment-declined-epic.json', label: 'Payment declined, Epic' },
    { file: 'payment-declined-anthology.json', label: 'Payment declined, Anthology' },
    { file: 'bank-cut-off-epic.json', label: 'Bank cut off, Epic' },
  ];

  protected start(): void {
    void this.lab.start(this.scenario(), this.sagaType());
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
