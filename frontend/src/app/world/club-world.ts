import { Component, ElementRef, OnDestroy, afterNextRender, effect, inject, signal, viewChild } from '@angular/core';
import * as Phaser from 'phaser';
import { SagaLab } from '../lab/saga-lab';
import { ClubScene } from './club-scene';

/** Hosts the Phaser game. Angular renders the panels; Phaser renders only the world, driven by played steps. */
@Component({
  selector: 'deuce-club-world',
  template: `<div #host class="host"></div>`,
  styles: `
    :host {
      display: block;
      border: 4px solid var(--paper);
      background: var(--grass);
    }
    .host {
      aspect-ratio: 16 / 9;
      width: 100%;
    }
    .host ::ng-deep canvas {
      image-rendering: pixelated;
    }
  `,
})
export class ClubWorld implements OnDestroy {
  private readonly host = viewChild.required<ElementRef<HTMLDivElement>>('host');
  private readonly lab = inject(SagaLab);
  private game?: Phaser.Game;
  private stopListening?: () => void;
  private destroyed = false;
  private readonly scene = signal<ClubScene | null>(null);

  constructor() {
    effect(() => this.scene()?.showFaults(this.lab.faults()));
    effect(() => this.scene()?.showGateTally(this.lab.gate()));
    effect(() => this.scene()?.showBoard(this.lab.board()));
    afterNextRender(async () => {
      // Text in the scene uses the pixel font, so wait until it is available.
      await document.fonts.load('16px "Kenney Pixel"');
      if (this.destroyed) return;
      const scene = new ClubScene((ready) => {
        this.scene.set(ready);
        let saga: string | null = null;
        const stopPlaying = this.lab.onPlayed((played) => {
          // A new saga starts on an empty club (a doubles booking's hold, a lesson's coach).
          if (played.step.sagaId !== saga || played.step.step === 'HOLD_SLOT' && played.step.sagaType !== 'lesson') {
            ready.reset();
          }
          saga = played.step.sagaId;
          ready.play(played);
        });
        const stopGate = this.lab.onGate((update) => ready.gate(update));
        this.stopListening = () => {
          stopPlaying();
          stopGate();
        };
      });
      this.game = new Phaser.Game({
        type: Phaser.AUTO,
        parent: this.host().nativeElement,
        width: 320,
        height: 180,
        pixelArt: true,
        backgroundColor: '#8fd16a',
        banner: false,
        scale: { mode: Phaser.Scale.FIT, autoCenter: Phaser.Scale.CENTER_BOTH },
        scene: [scene],
      });
    });
  }

  ngOnDestroy(): void {
    this.destroyed = true;
    this.stopListening?.();
    this.game?.destroy(true);
  }
}
