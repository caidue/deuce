import { Component, computed, inject } from '@angular/core';
import { Icon } from './icons';
import { ThemeService } from './theme';

/** The switch between the light and the dark theme, in the top bar. */
@Component({
  selector: 'deuce-theme-toggle',
  imports: [Icon],
  template: `
    <button type="button" class="toggle" role="switch" [attr.aria-checked]="dark()" [attr.aria-label]="label()"
            [title]="label()" (click)="theme.toggle()">
      <span class="knob"><deuce-icon [name]="dark() ? 'moon' : 'sun'" [size]="14" /></span>
    </button>
  `,
  styles: `
    .toggle {
      position: relative;
      width: 52px;
      height: 28px;
      padding: 0;
      border-radius: 999px;
      border: 1.25px solid var(--line-strong);
      background: var(--surface-2);
      cursor: pointer;
      transition:
        background 0.3s,
        border-color 0.3s;
    }
    .toggle:hover {
      border-color: var(--edge);
    }
    .knob {
      position: absolute;
      top: 2.5px;
      left: 3px;
      width: 21px;
      height: 21px;
      border-radius: 50%;
      display: grid;
      place-items: center;
      background: var(--brand);
      color: var(--on-brand);
      box-shadow: var(--lift-sm);
      --icon-stroke: 2.2;
      transition: transform 0.35s cubic-bezier(0.3, 1.4, 0.5, 1);
    }
    .toggle[aria-checked='true'] .knob {
      transform: translateX(23px);
    }
  `,
})
export class ThemeToggle {
  protected readonly theme = inject(ThemeService);
  protected readonly dark = computed(() => this.theme.mode() === 'dark');
  protected readonly label = computed(() => (this.dark() ? 'Switch to the light theme' : 'Switch to the dark theme'));
}
