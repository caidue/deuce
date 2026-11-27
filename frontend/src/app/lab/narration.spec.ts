import { BoardUpdate, SagaStep } from './lab-types';
import { actingService, changesOf, ideaFor, narrate, narrateBoard, playerName, stepLabel, stepTone } from './narration';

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
    expect(narrate(base)).toBe('payment-service: Carla’s card is declined (6.00 €).');
    expect(narrate({ ...base, step: 'REFUND_SHARE', rejected: false, compensation: true, reason: null })).toBe(
      'Compensation: payment-service refunds Carla 6.00 €.',
    );
    expect(stepLabel(base)).toBe('Charge Carla');
  });

  it('tells what the rain did to the booking', () => {
    const rain = { ...base, service: 'booking-service', rejected: false, playerId: null, amountCents: null, reason: 'RAINED_OUT' };
    expect(narrate({ ...rain, step: 'RAIN_OUT' })).toBe('It rains: booking-service puts the match on the waitlist for the indoor court.');
    expect(narrate({ ...rain, step: 'CANCEL_BOOKING', compensation: true })).toBe(
      'Compensation: no indoor court came free, so booking-service cancels the booking (rained out).',
    );
    expect(stepLabel({ ...rain, step: 'MOVE_INDOORS' })).toBe('Move indoors');
  });

  it('tells the lesson saga from the club, with the charge as its pivot', () => {
    const lesson = { ...base, sagaType: 'lesson', service: 'coaching-service', rejected: false, reason: null, amountCents: 6000 };
    expect(narrate({ ...lesson, step: 'CHARGE_LESSON' })).toBe(
      'Pivot: payment-service charges Carla 60.00 €. From here on the saga only moves forward.',
    );
    expect(narrate({ ...lesson, step: 'PAY_OUT', playerId: 'coach:mila', amountCents: 4500 })).toBe(
      'payment-service pays coach Mila 45.00 €.',
    );
    expect(narrate({ ...lesson, step: 'PAY_OUT', playerId: 'club', amountCents: 1500 })).toBe(
      'payment-service pays the club its court fee, 15.00 €.',
    );
    expect(narrate({ ...lesson, step: 'CANCEL_BOOKING', compensation: true, reason: 'PAYMENT_DECLINED' })).toBe(
      'Compensation: booking-service gives the court back (payment declined).',
    );
    expect(stepLabel({ ...lesson, step: 'PAY_OUT', playerId: 'club' })).toBe('Pay club');
    expect(stepLabel({ ...lesson, step: 'CHARGE_LESSON' })).toBe('Charge Carla');
    expect(stepTone({ ...lesson, step: 'CHARGE_LESSON' })).toBe('pivot');
    expect(actingService({ ...lesson, step: 'CHARGE_LESSON' })).toBe('payment-service');
    expect(actingService({ ...lesson, step: 'RESERVE_COACH' })).toBe('coaching-service');
  });

  it('shows a step it does not know as it is (SagaStep.v2 names steps freely)', () => {
    const unknown = { ...base, step: 'SERVE_ACE' as SagaStep['step'], rejected: false };
    expect(narrate(unknown)).toBe('payment-service: SERVE_ACE');
    expect(stepLabel(unknown)).toBe('Serve ace');
  });

  it('tells what an entry did to the board', () => {
    const board: BoardUpdate = {
      name: 'Club Cup',
      drawSize: 2,
      draw: [
        { playerId: 'lab-1-ana', rating: 1500 },
        { playerId: 'lab-1-ben', rating: 1400 },
      ],
      waitlist: [{ playerId: 'lab-1-carla', rating: 1300 }],
      playerId: 'lab-1-carla',
      change: 'WAITLISTED',
    };
    expect(narrateBoard(board)).toBe('Carla (1300) enters, but the draw is stronger: number 1 on the waitlist.');
    expect(narrateBoard({ ...board, playerId: 'lab-1-ben', change: 'IN_DRAW' })).toBe('Ben (1400) enters and is in the draw at 2.');
  });

  it("tells a lesson's cancellation, which is a saga of its own with its pivot first", () => {
    const cancel = { ...base, sagaType: 'lesson', service: 'coaching-service', rejected: false, reason: null, amountCents: 6000 };
    expect(narrate({ ...cancel, step: 'CANCEL_LESSON' })).toBe(
      'Carla cancels in time. Pivot of the cancellation: from here, all money goes back.',
    );
    expect(narrate({ ...cancel, step: 'REVERSE_PAYOUT', compensation: true, playerId: 'coach:mila', amountCents: 4500 })).toBe(
      'Compensation: coach Mila returns the payout, 45.00 €.',
    );
    expect(stepLabel({ ...cancel, step: 'REVERSE_PAYOUT', playerId: 'club' })).toBe('Reverse club');
  });

  it('tells a late cancellation, where the club keeps its court fee', () => {
    const late = { ...base, sagaType: 'lesson', service: 'coaching-service', rejected: false, step: 'CANCEL_LESSON' as const };
    expect(narrate({ ...late, reason: 'LATE_CANCELLATION', amountCents: 4500 })).toBe(
      'Carla cancels late: the club keeps its court fee. Pivot of the cancellation: the rest goes back.',
    );
  });

  it('explains each step: the saga at its first step, then rejections, compensations and the pivot', () => {
    const hold = { ...base, service: 'booking-service', step: 'HOLD_SLOT' as const, rejected: false, reason: null };
    expect(ideaFor(hold, 'epic', true).title).toBe('Epic: sync · atomic · orchestrated');
    expect(ideaFor(base, 'epic', false).title).toBe('A rejection is a business answer');
    expect(ideaFor({ ...base, rejected: false, compensation: true }, 'anthology', false).title).toBe('Compensation, not rollback');
    const lesson = { ...base, sagaType: 'lesson', rejected: false, step: 'CHARGE_LESSON' as const };
    expect(ideaFor(lesson, 'lesson', false).title).toBe('The pivot transaction');
    expect(changesOf({ ...base, rejected: false })).toEqual([{ sign: '+', text: 'Carla charged 6.00 €' }]);
    expect(changesOf(base)[0].sign).toBe('!');
  });
});
