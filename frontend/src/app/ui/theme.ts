import { DOCUMENT, Injectable, effect, inject, signal } from '@angular/core';

export type ThemeMode = 'light' | 'dark';

const KEY = 'deuce.theme';

/**
 * Light or dark ("night session") theme. It follows the system setting until the reader picks one, then remembers
 * the pick. The theme is the `data-theme` attribute on <html>; index.html sets it before the first paint.
 */
@Injectable({ providedIn: 'root' })
export class ThemeService {
  private readonly doc = inject(DOCUMENT);
  private readonly media = this.doc.defaultView?.matchMedia?.('(prefers-color-scheme: dark)');
  private picked = read(this.doc);

  readonly mode = signal<ThemeMode>(this.picked ?? (this.media?.matches ? 'dark' : 'light'));

  constructor() {
    this.media?.addEventListener?.('change', (e) => {
      if (!this.picked) this.mode.set(e.matches ? 'dark' : 'light');
    });
    effect(() => {
      const mode = this.mode();
      const root = this.doc.documentElement;
      root.dataset['theme'] = mode;
      this.doc.querySelector('meta[name="theme-color"]')?.setAttribute('content', mode === 'dark' ? '#0a1015' : '#eaefec');
    });
  }

  toggle(): void {
    const next: ThemeMode = this.mode() === 'dark' ? 'light' : 'dark';
    this.picked = next;
    try {
      this.doc.defaultView?.localStorage.setItem(KEY, next);
    } catch {
      // Storage can be blocked; the theme then lasts for this visit.
    }
    this.mode.set(next);
  }
}

function read(doc: Document): ThemeMode | null {
  try {
    const value = doc.defaultView?.localStorage.getItem(KEY);
    return value === 'light' || value === 'dark' ? value : null;
  } catch {
    return null;
  }
}
