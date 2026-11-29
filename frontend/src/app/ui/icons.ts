import { Component, computed, input } from '@angular/core';

/** Line icons drawn for Deuce on a 24 × 24 grid (stroked, round caps). Original, no icon library. */
export const ICONS = {
  users: 'M9 11a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7Z M2.5 20c0-3.6 2.9-6 6.5-6s6.5 2.4 6.5 6 M16 4.3a3.3 3.3 0 0 1 0 6.4 M18 14.3c2.1.6 3.5 2.6 3.5 5.7',
  user: 'M12 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8Z M4.5 21c0-4 3.4-7 7.5-7s7.5 3 7.5 7',
  crowd:
    'M12 9.5a2.8 2.8 0 1 0 0-5.6 2.8 2.8 0 0 0 0 5.6Z M5.5 11a2.3 2.3 0 1 0 0-4.6 2.3 2.3 0 0 0 0 4.6Z M18.5 11a2.3 2.3 0 1 0 0-4.6 2.3 2.3 0 0 0 0 4.6Z M7 20c0-3.3 2.2-6 5-6s5 2.7 5 6 M1.5 18.5c0-2.5 1.6-4.5 4-4.5 1 0 1.9.3 2.6.9 M22.5 18.5c0-2.5-1.6-4.5-4-4.5-1 0-1.9.3-2.6.9',
  shield: 'M12 2.8 4.5 5.6v5.8c0 4.6 3.2 8.3 7.5 9.8 4.3-1.5 7.5-5.2 7.5-9.8V5.6L12 2.8Z M8.8 12l2.2 2.2 4.4-4.6',
  cloud: 'M7 18.5h10a4.5 4.5 0 0 0 .6-8.96A6 6 0 0 0 6.2 9.1 4.7 4.7 0 0 0 7 18.5Z',
  rain: 'M7 14.5h10a4 4 0 0 0 .5-7.97A5.5 5.5 0 0 0 6.9 6.6 4 4 0 0 0 7 14.5Z M8.5 17.5l-1 3 M12.5 17.5l-1 3 M16.5 17.5l-1 3',
  court: 'M4 4h16v16H4Z M4 12h16 M7 4v16 M17 4v16 M7 8h10 M7 16h10 M12 8v8',
  card: 'M3 6.5h18v11H3Z M3 10h18 M6.5 14.5h4',
  bell: 'M6 16.5V11a6 6 0 1 1 12 0v5.5l1.5 2h-15l1.5-2Z M10 20.5a2 2 0 0 0 4 0',
  flow: 'M6 3.5a2.5 2.5 0 1 1 0 5 2.5 2.5 0 0 1 0-5Z M18 3.5a2.5 2.5 0 1 1 0 5 2.5 2.5 0 0 1 0-5Z M12 15.5a2.5 2.5 0 1 1 0 5 2.5 2.5 0 0 1 0-5Z M8.5 6h7 M7.3 8.2l3.5 7.3 M16.7 8.2l-3.5 7.3',
  cap: 'M12 4 2 9l10 5 10-5-10-5Z M6 11.2V16c0 1.7 2.7 3 6 3s6-1.3 6-3v-4.8 M22 9v6',
  trophy: 'M7 4h10v5a5 5 0 0 1-10 0V4Z M7 6H4.5v1.5A3 3 0 0 0 7.5 10.5 M17 6h2.5v1.5a3 3 0 0 1-3 3 M12 14v3.5 M8.5 20.5h7 M10 17.5h4',
  clock: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18Z M12 7v5l3.5 2',
  database:
    'M4.5 6c0 1.66 3.36 3 7.5 3s7.5-1.34 7.5-3-3.36-3-7.5-3-7.5 1.34-7.5 3Z M4.5 6v12c0 1.66 3.36 3 7.5 3s7.5-1.34 7.5-3V6 M4.5 12c0 1.66 3.36 3 7.5 3s7.5-1.34 7.5-3',
  bolt: 'M13 2.5 4.5 13.5H12l-1 8 8.5-11H12l1-8Z',
  play: 'M7.5 4.8v14.4L19 12 7.5 4.8Z',
  replay: 'M3.5 12a8.5 8.5 0 1 0 2.5-6 M3.5 3.5V8h4.5 M10.5 9.2v5.6l4.6-2.8-4.6-2.8Z',
  check: 'M5 12.5l4.5 4.5L19 7.5',
  x: 'M6.5 6.5l11 11 M17.5 6.5l-11 11',
  undo: 'M9 14 4 9l5-5 M4 9h10.5a5.5 5.5 0 0 1 0 11H11',
  diamond: 'M12 3.5 20.5 12 12 20.5 3.5 12 12 3.5Z',
  alert: 'M12 3.5 2.5 20h19L12 3.5Z M12 10v4.5 M12 17.2v.3',
  info: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18Z M12 11v5.5 M12 7.8v.2',
  refresh: 'M20 11a8 8 0 0 0-14.6-4.5L3.5 9 M3.5 4v5h5 M4 13a8 8 0 0 0 14.6 4.5l1.9-2.5 M20.5 20v-5h-5',
  ban: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18Z M5.6 5.6l12.8 12.8',
  hourglass: 'M6.5 3h11 M6.5 21h11 M7.5 3v3.5L12 12l4.5-5.5V3 M7.5 21v-3.5L12 12l4.5 5.5V21',
  gauge: 'M3.5 16a8.5 8.5 0 1 1 17 0 M12 16l4-5.5 M7 16h.01 M17 16h.01',
  scissors: 'M6 9a3 3 0 1 0 0-6 3 3 0 0 0 0 6Z M6 21a3 3 0 1 0 0-6 3 3 0 0 0 0 6Z M8.1 7.9 19.5 19.5 M8.1 16.1 19.5 4.5',
  calendarX: 'M4 5.5h16v15H4Z M4 10h16 M8.5 3v4 M15.5 3v4 M10 13.5l4 4 M14 13.5l-4 4',
  layers: 'M12 3 2.5 8l9.5 5 9.5-5L12 3Z M2.5 12.5l9.5 5 9.5-5 M2.5 17l9.5 5 9.5-5',
  cube: 'M12 2.8 20 7.4v9.2l-8 4.6-8-4.6V7.4l8-4.6Z M4 7.4l8 4.6 8-4.6 M12 12v9.2',
  chart: 'M4 20h16 M7 16.5V11 M12 16.5V6 M17 16.5v-3.5',
  arrowRight: 'M5 12h14 M13 6l6 6-6 6',
  bulb: 'M9 18h6 M10 21h4 M12 3a6 6 0 0 0-3.5 10.9c.6.5 1 1.2 1 2V16h5v-.1c0-.8.4-1.5 1-2A6 6 0 0 0 12 3Z',
  server: 'M4 4.5h16v6H4Z M4 13.5h16v6H4Z M7.5 7.5h.01 M7.5 16.5h.01',
  coins: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18Z M14.8 9.2a3 3 0 0 0-2.8-1.7c-1.7 0-3 1-3 2.3 0 3 6 1.6 6 4.6 0 1.3-1.3 2.3-3 2.3a3 3 0 0 1-2.9-1.8 M12 6v1.5 M12 16.5V18',
  pulse: 'M3 12h4l2.5-6 5 12 2.5-6h4',
  sun: 'M12 16.5a4.5 4.5 0 1 0 0-9 4.5 4.5 0 0 0 0 9Z M12 2.5v2 M12 19.5v2 M2.5 12h2 M19.5 12h2 M5.3 5.3l1.4 1.4 M17.3 17.3l1.4 1.4 M5.3 18.7l1.4-1.4 M17.3 6.7l1.4-1.4',
  moon: 'M20 14.5A8.5 8.5 0 0 1 9.5 4a8.5 8.5 0 1 0 10.5 10.5Z',
} as const;

export type IconName = keyof typeof ICONS;

@Component({
  selector: 'deuce-icon',
  template: `<svg viewBox="0 0 24 24" [attr.width]="size()" [attr.height]="size()" aria-hidden="true">
    <path [attr.d]="d()" />
  </svg>`,
  styles: `
    :host {
      display: inline-flex;
      flex: none;
      line-height: 0;
    }
    path {
      fill: none;
      stroke: currentColor;
      stroke-width: var(--icon-stroke, 1.8);
      stroke-linecap: round;
      stroke-linejoin: round;
    }
  `,
})
export class Icon {
  readonly name = input.required<IconName>();
  readonly size = input(16);
  protected readonly d = computed(() => ICONS[this.name()]);
}
