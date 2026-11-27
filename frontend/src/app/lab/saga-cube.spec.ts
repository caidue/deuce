import { TestBed } from '@angular/core/testing';
import { SagaCube } from './saga-cube';

describe('SagaCube', () => {
  function cube(selected: string, disabled = false) {
    const fixture = TestBed.createComponent(SagaCube);
    fixture.componentRef.setInput('selected', selected);
    fixture.componentRef.setInput('disabled', disabled);
    const picked: string[] = [];
    fixture.componentInstance.selectedChange.subscribe((id) => picked.push(id));
    fixture.detectChanges();
    return { fixture, picked, el: fixture.nativeElement as HTMLElement };
  }

  it('has a corner for every saga and twelve edges, three of them hidden', () => {
    const { el } = cube('epic');
    expect(el.querySelectorAll('.corner')).toHaveLength(8);
    expect(el.querySelectorAll('line')).toHaveLength(12);
    expect(el.querySelectorAll('line.back')).toHaveLength(3);
    expect(el.querySelector('.corner.selected')?.textContent).toContain('Epic');
    expect(el.querySelector('.corner.bad')?.textContent).toContain('Horror Story');
  });

  it('picks a corner by click, unless a run plays', () => {
    const { el, picked } = cube('epic');
    (el.querySelector('[aria-label^="Anthology"]') as SVGElement).dispatchEvent(new MouseEvent('click'));
    expect(picked).toEqual(['anthology']);

    const locked = cube('epic', true);
    (locked.el.querySelector('[aria-label^="Anthology"]') as SVGElement).dispatchEvent(new MouseEvent('click'));
    expect(locked.picked).toEqual([]);
  });
});
