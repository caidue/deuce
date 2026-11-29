import { Component, computed, inject } from '@angular/core';
import { Architecture } from './about/architecture';
import { EntryBoard } from './lab/entry-board';
import { RunHeader } from './lab/run-header';
import { RunResult } from './lab/run-result';
import { SagaComparison } from './lab/saga-comparison';
import { SagaLab } from './lab/saga-lab';
import { ScenarioList } from './lab/scenario-list';
import { StepDetail } from './lab/step-detail';
import { StepTimeline } from './lab/step-timeline';
import { SystemStage } from './stage/system-stage';
import { Icon } from './ui/icons';
import { Logo } from './ui/logo';
import { ThemeToggle } from './ui/theme-toggle';

/**
 * The lab page (docs/VISUAL_DESIGN.md): the scenario on the left (step 1), the saga switches and the run buttons above
 * the map (steps 2 and 3), the map in the middle, and on the right what the current step means and how the run ended.
 */
@Component({
  selector: 'deuce-root',
  imports: [
    Architecture, EntryBoard, Icon, Logo, RunHeader, RunResult, SagaComparison, ScenarioList, StepDetail,
    StepTimeline, SystemStage, ThemeToggle,
  ],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  protected readonly lab = inject(SagaLab);
  protected readonly tournament = computed(() => this.lab.runType() === 'tournament');
  protected readonly mode = computed(() => {
    const shown = this.lab.played().length > 0 || this.lab.board() !== null;
    if (this.lab.mode() === 'replay' && shown) return { tone: 'async', text: 'recorded run' };
    if (this.lab.playing()) return { tone: 'ok', text: 'live run' };
    return shown ? { tone: 'neutral', text: 'finished' } : { tone: 'neutral', text: 'ready' };
  });
  protected readonly status = computed(() => {
    if (this.lab.mode() === 'replay' && this.lab.playing()) {
      return { tone: 'async', text: 'Playing a recording', hint: 'A recorded run plays; live events wait' };
    }
    return this.lab.connected()
      ? { tone: 'ok', text: 'Live · lab-service', hint: 'Connected to the lab’s event stream' }
      : { tone: 'fail', text: 'Offline · recordings only', hint: 'lab-service does not answer; recorded runs still play' };
  });

  constructor() {
    this.lab.connect();
  }
}
