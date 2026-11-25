import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { TextBox } from './text-box';

describe('TextBox', () => {
  beforeEach(() => vi.useFakeTimers());
  afterEach(() => vi.useRealTimers());

  it('types the message one character per tick', async () => {
    const fixture = TestBed.createComponent(TextBox);
    fixture.componentRef.setInput('message', 'Deuce!');
    fixture.componentRef.setInput('tickMs', 10);
    fixture.detectChanges();

    vi.advanceTimersByTime(30);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Deu');
    expect(fixture.nativeElement.textContent).not.toContain('Deuce');

    vi.advanceTimersByTime(100);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Deuce!');
  });
});
