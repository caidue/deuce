import { SagaStep } from './lab-types';

const SERVICE_PLACES: Record<string, string> = {
  'booking-service': 'The clubhouse',
  'player-service': 'The locker room',
  'payment-service': 'The bank',
};

/** Short player name for lab players (lab-1a2b3c4d-carla → Carla). */
export function playerName(playerId: string | null): string {
  if (!playerId) return 'someone';
  const name = playerId.split('-').at(-1) ?? playerId;
  return name.charAt(0).toUpperCase() + name.slice(1);
}

function euros(cents: number | null): string {
  return cents == null ? '' : ` ${(cents / 100).toFixed(2)} €`;
}

/** One line for the text box: what happened, where, and why. */
export function narrate(step: SagaStep): string {
  const where = SERVICE_PLACES[step.service] ?? step.service;
  const who = playerName(step.playerId);
  const why = step.reason ? ` (${step.reason.replaceAll('_', ' ').toLowerCase()})` : '';
  switch (step.step) {
    case 'HOLD_SLOT':
      return `${where} holds the court for four players.`;
    case 'RESERVE_QUOTA':
      return step.rejected
        ? `${where} refuses: ${who} may not book${why}!`
        : `${where} stamps the quota of all four players.`;
    case 'CHARGE_SHARE':
      return step.rejected
        ? `${where} declines ${who}'s payment${euros(step.amountCents)}!`
        : `${where} charges ${who}${euros(step.amountCents)}.`;
    case 'CONFIRM_BOOKING':
      return step.rejected
        ? `${where} cannot confirm: the hold ran out!`
        : `${where} confirms the booking. Game on!`;
    case 'FAIL_BOOKING':
      return `UNDO: ${where} releases the court${why}.`;
    case 'REFUND_SHARE':
      return `UNDO: ${where} refunds ${who}${euros(step.amountCents)}.`;
    case 'RELEASE_QUOTA':
      return `UNDO: ${where} gives the players their quota back.`;
    case 'RAIN_OUT':
      return `Rain! ${where} puts the players on the waitlist for the indoor court.`;
    case 'MOVE_INDOORS':
      return `${where} moves the game to the indoor court. Game on, dry!`;
    case 'CANCEL_BOOKING':
      return `UNDO: no indoor court freed up. ${where} cancels the booking${why}.`;
  }
}

/** Menu-style label for the steps list. */
export function stepLabel(step: SagaStep): string {
  const labels: Record<SagaStep['step'], string> = {
    HOLD_SLOT: 'HOLD COURT',
    RESERVE_QUOTA: 'CHECK QUOTA',
    CHARGE_SHARE: `CHARGE ${playerName(step.playerId).toUpperCase()}`,
    CONFIRM_BOOKING: 'CONFIRM',
    FAIL_BOOKING: 'RELEASE COURT',
    REFUND_SHARE: `REFUND ${playerName(step.playerId).toUpperCase()}`,
    RELEASE_QUOTA: 'RELEASE QUOTA',
    RAIN_OUT: 'RAINED OUT',
    MOVE_INDOORS: 'MOVE INDOORS',
    CANCEL_BOOKING: 'CANCEL',
  };
  return labels[step.step];
}
