import { BoardUpdate, SagaStep } from './lab-types';
import { narrate, narrateBoard, playerName, stepLabel } from './narration';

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

  it('tells the lesson saga from the club, with the charge as its pivot', () => {
    const lesson = { ...base, sagaType: 'lesson', service: 'coaching-service', rejected: false, reason: null, amountCents: 6000 };
    expect(narrate({ ...lesson, step: 'CHARGE_LESSON' })).toBe(
      'PIVOT: the bank charges Carla 60.00 €. From here on, nothing is undone.',
    );
    expect(narrate({ ...lesson, step: 'PAY_OUT', playerId: 'coach:mila', amountCents: 4500 })).toBe('The bank pays coach Mila 45.00 €.');
    expect(narrate({ ...lesson, step: 'PAY_OUT', playerId: 'club', amountCents: 1500 })).toBe(
      'The bank pays the club its court fee 15.00 €.',
    );
    expect(narrate({ ...lesson, step: 'CANCEL_BOOKING', compensation: true, reason: 'PAYMENT_DECLINED' })).toBe(
      'UNDO: the clubhouse gives the court back (payment declined).',
    );
    expect(stepLabel({ ...lesson, step: 'PAY_OUT', playerId: 'club' })).toBe('PAY CLUB');
    expect(stepLabel({ ...lesson, step: 'CHARGE_LESSON' })).toBe('CHARGE CARLA ◆');
  });

  it('shows a step it does not know as it is (SagaStep.v2 names steps freely)', () => {
    const unknown = { ...base, step: 'SERVE_ACE' as SagaStep['step'], rejected: false };
    expect(narrate(unknown)).toBe('The bank: SERVE_ACE');
    expect(stepLabel(unknown)).toBe('SERVE ACE');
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
      'Carla cancels in time. PIVOT of the cancellation: from here, all money goes back.',
    );
    expect(narrate({ ...cancel, step: 'REVERSE_PAYOUT', compensation: true, playerId: 'coach:mila', amountCents: 4500 })).toBe(
      'UNDO: coach Mila gives the payout back 45.00 €.',
    );
    expect(stepLabel({ ...cancel, step: 'REVERSE_PAYOUT', playerId: 'club' })).toBe('TAKE BACK CLUB');
  });

  it('tells a late cancellation, where the club keeps its court fee', () => {
    const late = { ...base, sagaType: 'lesson', service: 'coaching-service', rejected: false, step: 'CANCEL_LESSON' as const };
    expect(narrate({ ...late, reason: 'LATE_CANCELLATION', amountCents: 4500 })).toBe(
      'Carla cancels late: the club keeps its court fee. PIVOT of the cancellation: the rest goes back.',
    );
  });
});
