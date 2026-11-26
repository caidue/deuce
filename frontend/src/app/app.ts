import { Component, inject } from '@angular/core';
import { EntryBoard } from './lab/entry-board';
import { LabControls } from './lab/lab-controls';
import { RunStats } from './lab/run-stats';
import { SagaLab } from './lab/saga-lab';
import { SagaComparison } from './lab/saga-comparison';
import { SagaSteps } from './lab/saga-steps';
import { TextBox } from './ui/text-box';
import { ClubWorld } from './world/club-world';

@Component({
  selector: 'deuce-root',
  imports: [ClubWorld, EntryBoard, LabControls, RunStats, SagaComparison, SagaSteps, TextBox],
  templateUrl: './app.html',
  styles: `
    :host {
      display: grid;
      grid-template-columns: minmax(0, 3fr) minmax(260px, 1fr);
      grid-template-rows: auto auto;
      align-items: start;
      gap: 12px;
      max-width: 1400px;
      margin: 0 auto;
      padding: 12px;
    }
    .top {
      grid-column: 1 / -1;
      display: flex;
      gap: 24px;
      align-items: baseline;
    }
    .live {
      color: var(--ok);
    }
    .offline {
      color: var(--fail);
    }
    .replay {
      color: var(--async);
    }
    main,
    aside {
      display: flex;
      flex-direction: column;
      gap: 12px;
    }
  `,
})
export class App {
  protected readonly lab = inject(SagaLab);

  constructor() {
    this.lab.connect();
  }
}
