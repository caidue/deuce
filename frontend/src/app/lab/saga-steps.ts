import { Component, computed, inject } from '@angular/core';
import { MenuBox } from '../ui/menu-box';
import { stepLabel } from './narration';
import { SagaLab } from './saga-lab';

const SERVICE_SHORT: Record<string, string> = {
  'booking-service': 'club',
  'player-service': 'players',
  'payment-service': 'bank',
  'coaching-service': 'coach',
};

/** The followed saga as an RPG menu: ✓ done, ✗ rejected, ↺ compensation, with the real time since the start. */
@Component({
  selector: 'deuce-saga-steps',
  imports: [MenuBox],
  template: `
    <deuce-menu-box [title]="title()">
      @for (p of lab.played(); track p.step.stepId) {
        <div class="row" [class.undo]="p.step.compensation" [class.fail]="p.step.rejected">
          <span class="icon">{{ p.step.rejected ? '✗' : p.step.compensation ? '↺' : '✓' }}</span>
          <span class="name">{{ label(p.step) }}</span>
          <span class="where">{{ short(p.step.service) }}</span>
          <span class="time">+{{ p.sinceStartMillis }} ms</span>
        </div>
      } @empty {
        <span class="muted">{{ lab.board() ? 'No saga: one lock per tournament decides the entries one by one.' : 'No saga yet.' }}</span>
      }
    </deuce-menu-box>
  `,
  styles: `
    .row {
      display: grid;
      grid-template-columns: 1.2em 1fr auto auto;
      gap: 8px;
      font-size: 20px;
    }
    .undo {
      color: var(--undo);
    }
    .fail {
      color: var(--fail);
    }
    .where,
    .time,
    .muted {
      opacity: 0.6;
    }
  `,
})
export class SagaSteps {
  protected readonly lab = inject(SagaLab);
  protected readonly title = computed(() => {
    const type = this.lab.played()[0]?.sagaType;
    return type ? `Saga steps (${type})` : 'Saga steps';
  });
  protected readonly label = stepLabel;

  protected short(service: string): string {
    return SERVICE_SHORT[service] ?? service;
  }
}
