import { SagaStep } from './lab-types';
import { narrate, playerName, stepLabel } from './narration';

const base: SagaStep = {
  stepId: '1',
  sagaId: 's',
  sagaType: 'epic',
  service: 'payment-service',
  step: 'CHARGE_SHARE',
  compensation: false,
  rejected: true,
  reason: 'DECLINED',
  playerId: 'lab-1a2b3c4d-carla',
  amountCents: 600,
  occurredAt: '2026-11-26T10:00:00Z',
};

describe('narration', () => {
  it('names lab players by their first name', () => {
    expect(playerName('lab-1a2b3c4d-carla')).toBe('Carla');
    expect(playerName(null)).toBe('someone');
  });

  it('tells what happened, where and to whom', () => {
    expect(narrate(base)).toBe("The bank declines Carla's payment 6.00 €!");
    expect(narrate({ ...base, step: 'REFUND_SHARE', rejected: false, compensation: true, reason: null })).toBe(
      'UNDO: The bank refunds Carla 6.00 €.',
    );
    expect(stepLabel(base)).toBe('CHARGE CARLA');
  });

  it('tells what the rain did to the booking', () => {
    const rain = { ...base, service: 'booking-service', rejected: false, playerId: null, amountCents: null, reason: 'RAINED_OUT' };
    expect(narrate({ ...rain, step: 'RAIN_OUT' })).toBe('Rain! The clubhouse puts the players on the waitlist for the indoor court.');
    expect(narrate({ ...rain, step: 'CANCEL_BOOKING', compensation: true })).toBe(
      'UNDO: no indoor court freed up. The clubhouse cancels the booking (rained out).',
    );
    expect(stepLabel({ ...rain, step: 'MOVE_INDOORS' })).toBe('MOVE INDOORS');
  });
});
