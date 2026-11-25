import { Component, input } from '@angular/core';

/** Retro "menu box" frame used for every UI panel. */
@Component({
  selector: 'deuce-menu-box',
  template: `
    @if (title()) {
      <header>{{ title() }}</header>
    }
    <ng-content />
  `,
  styles: `
    :host {
      display: block;
      background: var(--paper);
      color: var(--ink);
      border: 4px solid var(--ink);
      outline: 2px solid var(--paper);
      padding: 8px 12px;
    }
    header {
      margin-bottom: 8px;
    }
  `,
})
export class MenuBox {
  readonly title = input<string>();
}
