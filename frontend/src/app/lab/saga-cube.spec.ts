import { TestBed } from '@angular/core/testing';
import { SagaCube } from './saga-cube';

describe('SagaCube', () => {
  function cube(selected: string) {
    const fixture = TestBed.createComponent(SagaCube);
    fixture.componentRef.setInput('selected', selected);
    const picked: string[] = [];
    fixture.componentInstance.selectedChange.subscribe((id) => picked.push(id));
    fixture.detectChanges();
    return { fixture, picked, el: fixture.nativeElement as HTMLElement };
  }

  it('has a corner for every saga and twelve edges', () => {
    const { el } = cube('epic');
    expect(el.querySelectorAll('.corner')).toHaveLength(8);
    expect(el.querySelectorAll('line')).toHaveLength(12);
    expect(el.textContent).toContain('☠ Horror Story');
  });

  it('flips one switch to the neighbouring corner', () => {
    const { el, picked } = cube('epic');
    const [communication, consistency, coordination] = Array.from(el.querySelectorAll('button'));
    communication.click();
    consistency.click();
    coordination.click();
    expect(picked).toEqual(['fantasy-fiction', 'fairy-tale', 'phone-tag']);
  });

  it('picks a corner by click', () => {
    const { el, picked } = cube('epic');
    (el.querySelector('[aria-label^="Anthology"]') as SVGElement).dispatchEvent(new MouseEvent('click'));
    expect(picked).toEqual(['anthology']);
  });
});
