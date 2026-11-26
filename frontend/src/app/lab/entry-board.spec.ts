import { BoardUpdate } from './lab-types';
import { moveOf } from './entry-board';

const before: BoardUpdate = {
  name: 'Cup',
  drawSize: 1,
  draw: [{ playerId: 'ana', rating: 1500 }],
  waitlist: [{ playerId: 'ben', rating: 1400 }],
  playerId: 'ben',
  change: 'WAITLISTED',
};

describe('entry board', () => {
  it('marks who entered, who moved up into the draw and who was pushed down', () => {
    expect(moveOf('carla', before, 'draw')).toBe('new');
    expect(moveOf('ben', before, 'draw')).toBe('up');
    expect(moveOf('ana', before, 'waitlist')).toBe('down');
    expect(moveOf('ana', before, 'draw')).toBeNull();
    expect(moveOf('ana', null, 'draw')).toBeNull();
  });
});
