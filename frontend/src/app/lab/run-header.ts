import { Component, computed, inject } from '@angular/core';
import { Icon } from '../ui/icons';
import { KINDS, RECORDINGS, RunRecording, SAGAS, SCENARIOS, Saga, saga, scenarioInfo, scenarioKind } from './lab-types';
import { SagaLab } from './saga-lab';

type Switch = 'sync' | 'atomic' | 'orchestrated';

/**
 * The run's header: which scenario (step 1), the three saga switches (step 2), and the buttons that run it live or
 * play its recording (step 3).
 */
@Component({
  selector: 'deuce-run-header',
  imports: [Icon],
  template: `
    <div class="title-row">
      <div class="title">
        <div class="eyebrow">{{ kindTitle() }} · scenario {{ position() }}</div>
        <h1>{{ info().label }} <span class="tag" [attr.data-tone]="tagTone()">{{ info().tag }}</span></h1>
        <p>{{ info().summary }}</p>
      </div>
      <div class="actions">
        <span class="num">3</span>
        @if (recording(); as r) {
          <button type="button" class="btn" [disabled]="lab.playing()" (click)="watch(r.file)"
                  title="Play a run recorded against the real services">
            <deuce-icon name="replay" [size]="16" /> Watch recording
          </button>
        }
        <button type="button" class="btn primary" [disabled]="lab.playing() || !lab.connected()" (click)="lab.start()"
                [title]="lab.connected() ? 'Start a run on the real services' : 'lab-service is offline: recorded runs still play'">
          @if (lab.playing()) {
            <span class="spinner"></span> {{ lab.mode() === 'replay' ? 'Playing…' : 'Running…' }}
          } @else {
            <deuce-icon name="play" [size]="15" /> Run live
          }
        </button>
      </div>
    </div>

    <div class="saga-bar">
      <span class="num">2</span>
      @if (kind() === 'doubles') {
        @for (sw of switchRows; track sw.key) {
          <div class="switch">
            <span class="eyebrow">{{ sw.title }}</span>
            <div class="seg" role="radiogroup" [attr.aria-label]="sw.title">
              @for (option of sw.options; track option.value) {
                <button type="button" role="radio" [attr.aria-checked]="current()[sw.key] === option.value"
                        [disabled]="lab.playing()" (click)="flip(sw.key, option.value)">{{ option.label }}</button>
              }
            </div>
          </div>
        }
        <div class="result">
          <span class="eyebrow">Saga</span>
          <strong>{{ current().name }}</strong>
          @if (current().id === 'horror-story') {
            <span class="tag" data-tone="fail">anti-pattern</span>
          }
        </div>
      } @else {
        <div class="fixed">
          <span class="eyebrow">Saga</span>
          @if (kind() === 'lesson') {
            <p><strong>The lesson saga</strong> · orchestrated by coaching-service on Temporal, with the charge as its
              pivot: before it every step can be undone, after it every step is retried until it succeeds.</p>
          } @else {
            <p><strong>No saga</strong> · one Postgres row lock per tournament decides each entry; Redis serves the
              entry board to readers (CQRS).</p>
          }
        </div>
      }
    </div>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: 14px;
    }
    .title-row {
      display: flex;
      align-items: flex-start;
      justify-content: space-between;
      gap: 24px;
    }
    .title {
      display: flex;
      flex-direction: column;
      gap: 6px;
      min-width: 0;
    }
    h1 {
      display: flex;
      align-items: center;
      gap: 12px;
      font-size: 26px;
      line-height: 1.15;
      font-weight: 750;
      letter-spacing: -0.025em;
    }
    .title p {
      max-width: 64ch;
      color: var(--ink-2);
      font-size: 13.5px;
    }
    .actions {
      display: flex;
      align-items: center;
      gap: 10px;
      padding-top: 16px;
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
    .btn.primary {
      min-width: 128px;
    }
    .spinner {
      width: 13px;
      height: 13px;
      border-radius: 50%;
      border: 2px solid var(--edge);
      border-right-color: transparent;
      animation: spin 0.8s linear infinite;
    }
    @keyframes spin {
      to {
        transform: rotate(360deg);
      }
    }
    .saga-bar {
      display: flex;
      align-items: center;
      flex-wrap: wrap;
      gap: 10px 18px;
      padding: 10px 14px;
      border: 1px solid var(--line);
      border-radius: 12px;
      background: var(--surface);
    }
    .switch,
    .result,
    .fixed {
      display: flex;
      flex-direction: column;
      gap: 5px;
    }
    .result {
      margin-left: auto;
      align-items: flex-end;
    }
    .result strong {
      font-size: 17px;
      font-weight: 750;
      letter-spacing: -0.01em;
      line-height: 1.1;
    }
    .fixed {
      flex: 1;
    }
    .fixed p {
      font-size: 13px;
      color: var(--ink-2);
    }
  `,
})
export class RunHeader {
  protected readonly lab = inject(SagaLab);
  protected readonly info = computed(() => scenarioInfo(this.lab.scenario()));
  protected readonly kind = computed(() => scenarioKind(this.lab.scenario()));
  protected readonly kindTitle = computed(() => KINDS.find((k) => k.kind === this.kind())?.title ?? '');
  protected readonly position = computed(() => {
    const same = SCENARIOS.filter((s) => s.kind === this.kind());
    return `${same.findIndex((s) => s.id === this.lab.scenario()) + 1} of ${same.length}`;
  });
  protected readonly tagTone = computed(() => {
    const tag = this.info().tag;
    if (tag === 'happy path') return 'ok';
    if (tag === 'compensation' || tag === 'cancellation' || tag === 'fee') return 'undo';
    if (tag === 'rejection' || tag === 'network') return 'fail';
    if (tag === 'latency' || tag === 'retry' || tag === 'load') return 'async';
    return 'sync';
  });
  protected readonly current = computed(() => saga(this.lab.sagaType()));
  protected readonly recording = computed(() =>
    RECORDINGS.find((r) => r.scenario === this.lab.scenario() && r.sagaType === this.lab.runType()),
  );

  protected readonly switchRows: { key: Switch; title: string; options: { value: boolean; label: string }[] }[] = [
    { key: 'sync', title: 'Communication', options: [{ value: true, label: 'Sync' }, { value: false, label: 'Async' }] },
    { key: 'atomic', title: 'Consistency', options: [{ value: true, label: 'Atomic' }, { value: false, label: 'Eventual' }] },
    {
      key: 'orchestrated',
      title: 'Coordination',
      options: [{ value: true, label: 'Orchestrated' }, { value: false, label: 'Choreographed' }],
    },
  ];

  /** Sets one switch and keeps the other two: every combination is one of the eight sagas. */
  protected flip(key: Switch, value: boolean): void {
    const now: Saga = this.current();
    const next = SAGAS.find((s) => s[key] === value && (['sync', 'atomic', 'orchestrated'] as const).every((k) => k === key || s[k] === now[k]));
    if (next && next.id !== now.id) this.lab.select(this.lab.scenario(), next.id);
  }

  protected async watch(file: string): Promise<void> {
    const response = await fetch(`replays/${file}`);
    this.lab.replay((await response.json()) as RunRecording);
  }
}
