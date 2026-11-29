import { Component, inject } from '@angular/core';
import { Icon, IconName } from '../ui/icons';
import { KINDS, RECORDINGS, RunRecording, SCENARIOS } from './lab-types';
import { SagaLab } from './saga-lab';

/** Step 1 of the lab: the scenario, grouped by what it books, and the recorded runs that play without a backend. */
@Component({
  selector: 'deuce-scenario-list',
  imports: [Icon],
  template: `
    <header class="head">
      <span class="num">1</span>
      <div>
        <h2>Choose a scenario</h2>
        <p>What happens to the booking</p>
      </div>
    </header>

    @for (group of groups; track group.kind) {
      <div class="group" role="radiogroup" [attr.aria-label]="group.title">
        <div class="eyebrow group-title" [title]="group.summary">{{ group.title }}</div>
        @for (s of group.scenarios; track s.id) {
          <button type="button" role="radio" class="item" [attr.aria-checked]="lab.scenario() === s.id"
                  [disabled]="lab.playing()" (click)="lab.select(s.id)" [title]="s.summary">
            <span class="ic"><deuce-icon [name]="icon(s.icon)" [size]="15" /></span>
            <span class="label">{{ s.label }}</span>
          </button>
        }
      </div>
    }

    <div class="recordings">
      <div class="eyebrow group-title">Recorded runs <span>· play without a backend</span></div>
      @for (r of recordings; track r.file) {
        <button type="button" class="rec" [disabled]="lab.playing()" (click)="play(r.file)">
          <deuce-icon name="replay" [size]="14" />
          <span>{{ r.label }}</span>
        </button>
      }
      <label class="rec file" [class.disabled]="lab.playing()">
        <deuce-icon name="layers" [size]="14" />
        <span>Open a recording file…</span>
        <input type="file" accept="application/json" [disabled]="lab.playing()" (change)="open($event)" />
      </label>
    </div>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: 14px;
      padding: 16px 12px 14px;
    }
    .head {
      display: flex;
      gap: 10px;
      align-items: center;
      padding: 0 4px;
    }
    h2 {
      font-size: 15px;
      font-weight: 700;
      letter-spacing: -0.01em;
    }
    .head p {
      font-size: 12px;
      color: var(--muted);
    }
    .num {
      flex: none;
      width: 24px;
      height: 24px;
      border-radius: 50%;
      border: 1.5px solid var(--edge);
      background: var(--brand);
      color: var(--on-brand);
      display: grid;
      place-items: center;
      font: 700 12px/1 var(--mono);
      box-shadow: var(--lift-sm);
    }
    .group {
      display: flex;
      flex-direction: column;
      gap: 2px;
    }
    .group-title {
      padding: 0 6px 4px;
    }
    .group-title span {
      text-transform: none;
      letter-spacing: 0;
      font-weight: 500;
    }
    .item {
      display: grid;
      grid-template-columns: 26px 1fr;
      align-items: center;
      gap: 8px;
      width: 100%;
      padding: 5px 6px;
      border: 1.25px solid transparent;
      border-radius: 9px;
      background: none;
      text-align: left;
      cursor: pointer;
      transition:
        background 0.15s,
        border-color 0.15s;
    }
    .item:hover:not(:disabled) {
      background: var(--hover);
    }
    .item[aria-checked='true'] {
      background: var(--selected);
      color: var(--on-selected);
      border-color: var(--edge);
      box-shadow: var(--lift-sm);
    }
    .item:disabled {
      cursor: not-allowed;
    }
    .item:disabled:not([aria-checked='true']) {
      opacity: 0.45;
    }
    .ic {
      width: 26px;
      height: 26px;
      border-radius: 7px;
      display: grid;
      place-items: center;
      background: var(--surface-2);
      border: 1px solid var(--line);
      color: var(--ink-2);
    }
    .item[aria-checked='true'] .ic {
      background: var(--surface);
      border-color: var(--edge);
      color: var(--ink);
    }
    .label {
      font-size: 13px;
      font-weight: 550;
      line-height: 1.2;
    }
    .recordings {
      display: flex;
      flex-direction: column;
      gap: 1px;
      padding-top: 12px;
      border-top: 1px dashed var(--line-strong);
    }
    .rec {
      display: flex;
      align-items: center;
      gap: 8px;
      width: 100%;
      padding: 5px 8px;
      border: 0;
      border-radius: 8px;
      background: none;
      font-size: 12.5px;
      color: var(--ink-2);
      text-align: left;
      cursor: pointer;
    }
    .rec:hover:not(:disabled):not(.disabled) {
      background: var(--sync-soft);
      color: var(--sync-ink);
    }
    .rec:disabled,
    .rec.disabled {
      opacity: 0.45;
      cursor: not-allowed;
    }
    .file input {
      display: none;
    }
  `,
})
export class ScenarioList {
  protected readonly lab = inject(SagaLab);
  protected readonly groups = KINDS.map((k) => ({ ...k, scenarios: SCENARIOS.filter((s) => s.kind === k.kind) }));
  protected readonly recordings = RECORDINGS;

  protected icon(name: string): IconName {
    return name as IconName;
  }

  protected async play(file: string): Promise<void> {
    const response = await fetch(`replays/${file}`);
    this.lab.replay((await response.json()) as RunRecording);
  }

  protected async open(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (file) this.lab.replay(JSON.parse(await file.text()) as RunRecording);
    input.value = '';
  }
}
