import { Component, DestroyRef, inject, signal } from '@angular/core';
import { MenuBox } from './ui/menu-box';
import { TextBox } from './ui/text-box';
import { ClubWorld } from './world/club-world';

const INTRO = [
  'Welcome to Deuce! Four players are on their way to court 1.',
  'The booking office holds court 1 on the Redis scoreboard.',
  'A letter travels via the Kafka post office to the payment bank.',
  'Placeholder scene: nothing is wired to the backend yet.',
];

@Component({
  selector: 'deuce-root',
  imports: [ClubWorld, MenuBox, TextBox],
  templateUrl: './app.html',
  styles: `
    :host {
      display: grid;
      grid-template-columns: minmax(0, 3fr) minmax(220px, 1fr);
      grid-template-rows: auto auto auto;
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
    aside {
      display: flex;
      flex-direction: column;
      gap: 12px;
    }
    .muted {
      opacity: 0.6;
    }
  `,
})
export class App {
  protected readonly message = signal(INTRO[0]);

  constructor() {
    let i = 0;
    const timer = setInterval(() => this.message.set(INTRO[++i % INTRO.length]), 6000);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }
}
