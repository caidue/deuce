import { TestBed } from '@angular/core/testing';
import { LabApi } from './lab-api';
import { RunHeader } from './run-header';
import { SagaLab } from './saga-lab';

describe('RunHeader', () => {
  function header() {
    TestBed.configureTestingModule({ providers: [{ provide: LabApi, useValue: {} }] });
    const fixture = TestBed.createComponent(RunHeader);
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    const click = (label: string) => {
      [...el.querySelectorAll<HTMLButtonElement>('[role=radio]')].find((b) => b.textContent?.trim() === label)?.click();
      fixture.detectChanges();
    };
    return { el, click, lab: TestBed.inject(SagaLab) };
  }

  it('flips one switch at a time and lands on the neighbouring saga', () => {
    const { el, click, lab } = header();
    expect(el.querySelector('.result strong')?.textContent).toBe('Epic');
    click('Async');
    expect(lab.sagaType()).toBe('fantasy-fiction');
    click('Eventual');
    expect(lab.sagaType()).toBe('parallel');
    click('Choreographed');
    expect(lab.sagaType()).toBe('anthology');
    expect(el.querySelector('.result strong')?.textContent).toBe('Anthology');
  });

  it('shows the scenario and offers its recording when there is one', () => {
    const { el, lab } = header();
    expect(el.querySelector('h1')?.textContent).toContain('Payment declined');
    expect(el.textContent).toContain('Watch recording');
    lab.select('NO_MEMBERSHIP');
    TestBed.tick();
    expect(el.textContent).not.toContain('Watch recording');
  });
});
