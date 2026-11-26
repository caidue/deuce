import { BoardUpdate, SagaStep } from './lab-types';

const SERVICE_PLACES: Record<string, string> = {
  'booking-service': 'The clubhouse',
  'player-service': 'The locker room',
  'payment-service': 'The bank',
  'coaching-service': 'The coach',
};

/** Short player name for lab players (lab-1a2b3c4d-carla → Carla); payees too (coach:mila → Mila, club → the club). */
export function playerName(playerId: string | null): string {
  if (!playerId) return 'someone';
  if (playerId === 'club') return 'the club';
  const name = playerId.startsWith('coach:') ? playerId.slice('coach:'.length) : (playerId.split('-').at(-1) ?? playerId);
  return name.charAt(0).toUpperCase() + name.slice(1);
}

function euros(cents: number | null): string {
  return cents == null ? '' : ` ${(cents / 100).toFixed(2)} €`;
}

function reason(step: SagaStep): string {
  return step.reason ? ` (${step.reason.replaceAll('_', ' ').toLowerCase()})` : '';
}

/**
 * A lesson (ADR 0018): coaching-service orchestrates it and reports every step, so the line names who acts in the club
 * rather than the reporting service. The charge is the pivot: nothing after it is undone.
 */
function narrateLesson(step: SagaStep): string {
  const who = playerName(step.playerId);
  const why = reason(step);
  switch (step.step) {
    case 'RESERVE_COACH':
      return `The coach keeps the hour free for ${who}.`;
    case 'HOLD_SLOT':
      return step.rejected ? `The clubhouse cannot hold the court${why}!` : `The clubhouse holds a court for ${who}'s lesson.`;
    case 'CONFIRM_BOOKING':
      return step.rejected
        ? `The clubhouse cannot confirm: the hold ran out${why}!`
        : 'The clubhouse confirms the court, before any money moves.';
    case 'CHARGE_LESSON':
      return step.rejected
        ? `The bank declines ${who}'s card${euros(step.amountCents)}!`
        : `PIVOT: the bank charges ${who}${euros(step.amountCents)}. From here on, nothing is undone.`;
    case 'PAY_OUT':
      return step.playerId === 'club'
        ? `The bank pays the club its court fee${euros(step.amountCents)}.`
        : `The bank pays coach ${who}${euros(step.amountCents)}.`;
    case 'SETTLE_LESSON':
      return 'Coach and club are paid. Lesson on!';
    case 'CANCEL_BOOKING':
      return `UNDO: the clubhouse gives the court back${why}.`;
    case 'RELEASE_COACH':
      return `UNDO: the coach's hour is free again${why}.`;
    case 'CANCEL_LESSON':
      return step.reason === 'LATE_CANCELLATION'
        ? `${who} cancels late: the club keeps its court fee. PIVOT of the cancellation: the rest goes back.`
        : `${who} cancels in time. PIVOT of the cancellation: from here, all money goes back.`;
    case 'REFUND_LESSON':
      return `UNDO: the bank refunds ${who}${euros(step.amountCents)} at once.`;
    case 'REVERSE_PAYOUT':
      return step.playerId === 'club'
        ? `UNDO: the club gives its court fee back${euros(step.amountCents)}.`
        : `UNDO: coach ${who} gives the payout back${euros(step.amountCents)}.`;
    case 'CLOSE_LESSON':
      return 'All money went back. The lesson is closed.';
    default:
      return `${step.service}: ${step.step}`;
  }
}

/** One line for the text box: what happened, where, and why. */
export function narrate(step: SagaStep): string {
  if (step.sagaType === 'lesson') return narrateLesson(step);
  const where = SERVICE_PLACES[step.service] ?? step.service;
  const who = playerName(step.playerId);
  const why = reason(step);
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
    default:
      return `${where}: ${step.step}`;   // a step this UI does not know yet (SagaStep.v2 names steps freely)
  }
}

/** One line for a change of a tournament's entry list (ADR 0017). */
export function narrateBoard(board: BoardUpdate): string {
  const who = playerName(board.playerId);
  const rating = [...board.draw, ...board.waitlist].find((p) => p.playerId === board.playerId)?.rating;
  const rated = rating ? ` (${rating})` : '';
  switch (board.change) {
    case 'OPEN':
      return `Entries are open for the ${board.name}: ${board.drawSize} places in the draw.`;
    case 'IN_DRAW': {
      const place = board.draw.findIndex((p) => p.playerId === board.playerId) + 1;
      return `${who}${rated} enters and is in the draw at ${place}.`;
    }
    case 'WAITLISTED': {
      const place = board.waitlist.findIndex((p) => p.playerId === board.playerId) + 1;
      return `${who}${rated} enters, but the draw is stronger: number ${place} on the waitlist.`;
    }
    case 'WITHDRAWN':
      return `${who} withdraws. The first on the waitlist moves into the draw.`;
    default:
      return `${who}: ${board.change.replaceAll('_', ' ').toLowerCase()}.`;
  }
}

/** Menu-style label for the steps list. */
export function stepLabel(step: SagaStep): string {
  const labels: Record<string, string> = {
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
    RESERVE_COACH: 'RESERVE COACH',
    CHARGE_LESSON: `CHARGE ${playerName(step.playerId).toUpperCase()} ◆`,
    PAY_OUT: `PAY ${playerName(step.playerId).replace('the ', '').toUpperCase()}`,
    SETTLE_LESSON: 'SETTLED',
    RELEASE_COACH: 'FREE COACH',
    CANCEL_LESSON: 'CANCEL LESSON ◆',
    REFUND_LESSON: `REFUND ${playerName(step.playerId).toUpperCase()}`,
    REVERSE_PAYOUT: `TAKE BACK ${playerName(step.playerId).replace('the ', '').toUpperCase()}`,
    CLOSE_LESSON: 'CLOSED',
  };
  if (step.sagaType === 'lesson' && step.step === 'CANCEL_BOOKING') return 'GIVE COURT BACK';
  if (step.sagaType === 'lesson' && step.step === 'HOLD_SLOT') return 'HOLD COURT';
  return labels[step.step] ?? step.step.replaceAll('_', ' ');
}
