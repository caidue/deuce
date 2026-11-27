import type { SagaStep } from '../lab/lab-types';
import type { PlayedStep } from '../lab/saga-lab';
import { nodeStates, notifies, payees } from './stage-state';

function played(step: Partial<SagaStep>, sagaType: PlayedStep['sagaType'] = 'epic'): PlayedStep {
  return {
    sinceStartMillis: 0,
    sagaType,
    step: {
      stepId: Math.random().toString(),
      sagaId: 's',
      sagaType,
      service: 'booking-service',
      step: 'HOLD_SLOT',
      compensation: false,
      rejected: false,
      reason: null,
      playerId: null,
      amountCents: null,
      occurredAt: '2026-11-27T10:00:00Z',
      ...step,
    },
  };
}

describe('map state', () => {
  it('follows the court, the quota, the money and the workflow through a declined payment', () => {
    const steps = [
      played({ step: 'HOLD_SLOT' }),
      played({ step: 'RESERVE_QUOTA', service: 'player-service' }),
      played({ step: 'CHARGE_SHARE', service: 'payment-service', playerId: 'lab-1-ana', amountCents: 600 }),
      played({ step: 'CHARGE_SHARE', service: 'payment-service', playerId: 'lab-1-ben', rejected: true, amountCents: 600 }),
      played({ step: 'REFUND_SHARE', service: 'payment-service', playerId: 'lab-1-ana', compensation: true, amountCents: 600 }),
      played({ step: 'RELEASE_QUOTA', service: 'player-service', compensation: true }),
      played({ step: 'FAIL_BOOKING', compensation: true }),
    ];
    expect(nodeStates(steps.slice(0, 3), [], null, null)).toMatchObject({
      booking: { text: 'court held' },
      player: { text: 'quota reserved' },
      payment: { text: 'charged 6.00 €', tone: 'ok' },
      orchestrator: { text: 'workflow running' },
    });
    expect(nodeStates(steps.slice(0, 4), [], null, null).payment).toEqual({ text: 'Ben’s card declined', tone: 'fail' });
    expect(nodeStates(steps, [], null, null)).toMatchObject({
      booking: { text: 'court released', tone: 'undo' },
      player: { text: 'quota released' },
      payment: { text: 'refunded 6.00 €' },
      orchestrator: { text: 'compensated' },
      notification: { text: '1 notified' },
    });
  });

  it('notifies about outcomes, not about a lesson giving its court back', () => {
    expect(notifies(played({ step: 'CONFIRM_BOOKING' }))).toBe(true);
    expect(notifies(played({ step: 'CONFIRM_BOOKING', rejected: true }))).toBe(false);
    expect(notifies(played({ step: 'CANCEL_BOOKING', sagaType: 'lesson' }, 'lesson'))).toBe(false);
  });

  it('pays the club and the coach, and marks a coach the bank cannot reach', () => {
    const steps = [played({ step: 'PAY_OUT', playerId: 'club', amountCents: 1500, sagaType: 'lesson' }, 'lesson')];
    const unreachable = { link: 'coach:mila', kind: 'UNREACHABLE' as const, millis: 6000, active: true };
    expect(payees(steps, [unreachable])).toEqual([
      { id: 'club', name: 'club', state: { text: 'paid 15.00 €', tone: 'ok' } },
      { id: 'coach', name: 'coach Mila', state: { text: 'unreachable', tone: 'fail' } },
    ]);
  });

  it('shows the rush at the gateway and the cup in Redis', () => {
    const board = { name: 'Cup', drawSize: 8, draw: [{ playerId: 'a', rating: 1 }], waitlist: [], playerId: 'a', change: 'IN_DRAW' };
    const states = nodeStates([], [], { passed: 4, taken: 8, turnedBack: 2 }, board);
    expect(states.gateway?.text).toBe('4 in · 8 taken · 2 × 429');
    expect(states.redis?.text).toBe('draw 1/8 · waiting 0');
  });
});
