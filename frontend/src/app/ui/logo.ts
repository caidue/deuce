import { Component, input } from '@angular/core';

/** The Deuce mark: an isometric block in court green, with a ball's seam on top. */
@Component({
  selector: 'deuce-logo',
  template: `
    <svg viewBox="0 0 32 32" [attr.width]="size()" [attr.height]="size()" aria-hidden="true">
      <polygon points="16,3.5 27.5,10 16,16.5 4.5,10" fill="#d9efbd" />
      <polygon points="4.5,10 16,16.5 16,28.5 4.5,22" fill="#b6dc86" />
      <polygon points="16,16.5 27.5,10 27.5,22 16,28.5" fill="#86b955" />
      <path d="M9.2 7.6c3.3 1.1 4.6 3.6 3.6 6.4M22.8 7.6c-3.3 1.1-4.6 3.6-3.6 6.4" fill="none" stroke="#fffdf6" stroke-width="1.5" stroke-linecap="round" />
      <path d="M16 3.5 27.5 10v12L16 28.5 4.5 22V10L16 3.5Z M4.5 10 16 16.5 27.5 10 M16 16.5v12" fill="none"
            stroke="#201e1b" stroke-width="1.6" stroke-linejoin="round" />
    </svg>
  `,
  styles: `
    :host {
      display: inline-flex;
      line-height: 0;
    }
  `,
})
export class Logo {
  readonly size = input(28);
}
