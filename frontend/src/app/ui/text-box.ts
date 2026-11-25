import { Component, DestroyRef, computed, effect, inject, input, signal } from '@angular/core';

/** RPG-style dialog box that types its message character by character. */
@Component({
  selector: 'deuce-text-box',
  template: `<span>{{ visible() }}</span><span class="cursor" [class.done]="done()">▼</span>`,
  styles: `
    :host {
      display: flex;
      justify-content: space-between;
      gap: 12px;
      background: var(--paper);
      color: var(--ink);
      border: 4px solid var(--ink);
      outline: 2px solid var(--paper);
      padding: 12px;
      min-height: 64px;
    }
    .cursor {
      visibility: hidden;
    }
    .cursor.done {
      visibility: visible;
      animation: blink 1s steps(1) infinite;
    }
    @keyframes blink {
      50% {
        opacity: 0;
      }
    }
  `,
})
export class TextBox {
  readonly message = input.required<string>();
  readonly charsPerTick = input(1);
  readonly tickMs = input(30);

  private readonly shown = signal(0);
  protected readonly visible = computed(() => this.message().slice(0, this.shown()));
  protected readonly done = computed(() => this.shown() >= this.message().length);

  constructor() {
    let timer: ReturnType<typeof setInterval> | undefined;
    effect(() => {
      const length = this.message().length;
      const step = this.charsPerTick();
      clearInterval(timer);
      this.shown.set(0);
      timer = setInterval(() => {
        this.shown.update((n) => Math.min(n + step, length));
        if (this.shown() >= length) clearInterval(timer);
      }, this.tickMs());
    });
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }
}
