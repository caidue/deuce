import { BoardUpdate, RunType, SAGA_NOTES, SagaStep, SagaType, saga, switches } from './lab-types';

/** Short player name for lab players (lab-1a2b3c4d-carla → Carla); payees too (coach:mila → Mila, club → the club). */
export function playerName(playerId: string | null): string {
  if (!playerId) return 'someone';
  if (playerId === 'club') return 'the club';
  const name = playerId.startsWith('coach:') ? playerId.slice('coach:'.length) : (playerId.split('-').at(-1) ?? playerId);
  return name.charAt(0).toUpperCase() + name.slice(1);
}

export function euros(cents: number | null): string {
  return cents == null ? '' : `${(cents / 100).toFixed(2)} €`;
}

function reason(step: SagaStep): string {
  return step.reason ? ` (${step.reason.replaceAll('_', ' ').toLowerCase()})` : '';
}

function payee(step: SagaStep): string {
  return step.playerId === 'club' ? 'the club' : `coach ${playerName(step.playerId)}`;
}

/**
 * A lesson (ADR 0018): coaching-service orchestrates it and reports every step, so the line names the service that
 * does the work. The charge is the pivot: nothing after it is undone.
 */
function narrateLesson(step: SagaStep): string {
  const who = playerName(step.playerId);
  const why = reason(step);
  const amount = euros(step.amountCents);
  switch (step.step) {
    case 'RESERVE_COACH':
      return `coaching-service reserves the coach’s hour for ${who}.`;
    case 'HOLD_SLOT':
      return step.rejected ? `booking-service cannot hold the court${why}.` : `booking-service holds a court for ${who}’s lesson.`;
    case 'CONFIRM_BOOKING':
      return step.rejected
        ? `booking-service cannot confirm: the hold ran out${why}.`
        : 'booking-service confirms the court, before any money moves.';
    case 'CHARGE_LESSON':
      return step.rejected
        ? `payment-service: ${who}’s card is declined (${amount}).`
        : `Pivot: payment-service charges ${who} ${amount}. From here on the saga only moves forward.`;
    case 'PAY_OUT':
      return step.playerId === 'club'
        ? `payment-service pays the club its court fee, ${amount}.`
        : `payment-service pays ${payee(step)} ${amount}.`;
    case 'SETTLE_LESSON':
      return 'Coach and club are paid: the lesson is settled.';
    case 'CANCEL_BOOKING':
      return `Compensation: booking-service gives the court back${why}.`;
    case 'RELEASE_COACH':
      return `Compensation: coaching-service frees the coach’s hour${why}.`;
    case 'CANCEL_LESSON':
      return step.reason === 'LATE_CANCELLATION'
        ? `${who} cancels late: the club keeps its court fee. Pivot of the cancellation: the rest goes back.`
        : `${who} cancels in time. Pivot of the cancellation: from here, all money goes back.`;
    case 'REFUND_LESSON':
      return `Compensation: payment-service refunds ${who} ${amount} at once.`;
    case 'REVERSE_PAYOUT':
      return step.playerId === 'club'
        ? `Compensation: the club returns its court fee, ${amount}.`
        : `Compensation: ${payee(step)} returns the payout, ${amount}.`;
    case 'CLOSE_LESSON':
      return 'All money is back where it came from: the lesson is closed.';
    default:
      return `${step.service}: ${step.step}`;
  }
}

/** One sentence for the step: what happened, in which service, and why. */
export function narrate(step: SagaStep): string {
  if (step.sagaType === 'lesson') return narrateLesson(step);
  const who = playerName(step.playerId);
  const why = reason(step);
  const amount = euros(step.amountCents);
  switch (step.step) {
    case 'HOLD_SLOT':
      return 'booking-service holds the court for four players.';
    case 'RESERVE_QUOTA':
      return step.rejected
        ? `player-service refuses the booking: ${who} may not book${why}.`
        : 'player-service reserves the weekly quota of all four players.';
    case 'CHARGE_SHARE':
      return step.rejected ? `payment-service: ${who}’s card is declined (${amount}).` : `payment-service charges ${who} ${amount}.`;
    case 'CONFIRM_BOOKING':
      return step.rejected ? 'booking-service cannot confirm: the hold ran out.' : 'booking-service confirms the booking.';
    case 'FAIL_BOOKING':
      return `Compensation: booking-service releases the court${why}.`;
    case 'REFUND_SHARE':
      return `Compensation: payment-service refunds ${who} ${amount}.`;
    case 'RELEASE_QUOTA':
      return 'Compensation: player-service gives the players their quota back.';
    case 'RAIN_OUT':
      return 'It rains: booking-service puts the match on the waitlist for the indoor court.';
    case 'MOVE_INDOORS':
      return 'booking-service moves the match to the indoor court.';
    case 'CANCEL_BOOKING':
      return `Compensation: no indoor court came free, so booking-service cancels the booking${why}.`;
    default:
      return `${step.service}: ${step.step}`;   // a step this UI does not know yet (SagaStep.v2 names steps freely)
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

/** Short label for the timeline. */
export function stepLabel(step: SagaStep): string {
  const name = playerName(step.playerId);
  const payeeName = name.replace('the ', '');
  const labels: Record<string, string> = {
    HOLD_SLOT: 'Hold court',
    RESERVE_QUOTA: 'Reserve quota',
    CHARGE_SHARE: `Charge ${name}`,
    CONFIRM_BOOKING: 'Confirm',
    FAIL_BOOKING: 'Release court',
    REFUND_SHARE: `Refund ${name}`,
    RELEASE_QUOTA: 'Release quota',
    RAIN_OUT: 'Rained out',
    MOVE_INDOORS: 'Move indoors',
    CANCEL_BOOKING: 'Cancel booking',
    RESERVE_COACH: 'Reserve coach',
    CHARGE_LESSON: `Charge ${name}`,
    PAY_OUT: `Pay ${payeeName}`,
    SETTLE_LESSON: 'Settled',
    RELEASE_COACH: 'Free coach',
    CANCEL_LESSON: 'Cancel lesson',
    REFUND_LESSON: `Refund ${name}`,
    REVERSE_PAYOUT: `Reverse ${payeeName}`,
    CLOSE_LESSON: 'Closed',
  };
  if (step.sagaType === 'lesson' && step.step === 'CANCEL_BOOKING') return 'Give court back';
  if (labels[step.step]) return labels[step.step];
  const words = step.step.replaceAll('_', ' ').toLowerCase();
  return words.charAt(0).toUpperCase() + words.slice(1);
}

/** How a step moves the saga: forward, refused, undone, or past its point of no return. */
export type StepTone = 'forward' | 'rejected' | 'compensation' | 'pivot';

export function stepTone(step: SagaStep): StepTone {
  if (step.rejected) return 'rejected';
  if (step.compensation) return 'compensation';
  if (step.step === 'CHARGE_LESSON' || step.step === 'CANCEL_LESSON') return 'pivot';
  return 'forward';
}

export const TONE_TAGS: Record<StepTone, string> = {
  forward: 'Forward step',
  rejected: 'Rejected',
  compensation: 'Compensation',
  pivot: 'Pivot',
};

/** The service that did the work: lessons are reported by coaching-service, but the court and money live elsewhere. */
export function actingService(step: SagaStep): string {
  if (step.sagaType !== 'lesson') return step.service;
  switch (step.step) {
    case 'HOLD_SLOT':
    case 'CONFIRM_BOOKING':
    case 'CANCEL_BOOKING':
      return 'booking-service';
    case 'CHARGE_LESSON':
    case 'PAY_OUT':
    case 'REFUND_LESSON':
    case 'REVERSE_PAYOUT':
      return 'payment-service';
    default:
      return 'coaching-service';
  }
}

export interface Idea {
  title: string;
  text: string;
}

/**
 * The concept a step shows best, for the "key idea" box: what a reader should take from this moment of the saga.
 * The first step of a doubles booking explains the saga variant itself.
 */
export function ideaFor(step: SagaStep, sagaType: RunType, first: boolean): Idea {
  if (step.sagaType === 'lesson' || sagaType === 'lesson') return lessonIdea(step);
  if (step.rejected) {
    return {
      title: 'A rejection is a business answer',
      text:
        'The service answers “no” and commits nothing. The saga now knows which earlier steps it has to undo; ' +
        'there is no distributed rollback to rely on.',
    };
  }
  if (step.compensation) {
    return {
      title: 'Compensation, not rollback',
      text:
        'Every step was committed in its own service’s database. Undoing one is a new, opposite transaction: the ' +
        'refund sits next to the charge in the ledger.',
    };
  }
  if (step.step === 'RAIN_OUT') {
    return {
      title: 'A saga started by an event',
      text:
        'weather-service publishes RainStarted through its outbox. booking-service reacts on its own; the refunds ' +
        'and the quota release follow its events, whatever saga made the booking.',
    };
  }
  if (first && sagaType !== 'tournament') {
    const s = saga(sagaType as SagaType);
    return { title: `${s.name}: ${switches(s)}`, text: SAGA_NOTES[s.id].summary };
  }
  const s = saga(sagaType as SagaType);
  if (step.step === 'CONFIRM_BOOKING') {
    return s.atomic
      ? { title: 'Atomic outcome', text: 'The client is answered only now, when every service agrees: the booking is all or nothing.' }
      : {
          title: 'Eventual consistency',
          text: 'Each service committed its step as it went. The time between the first and the last commit is the inconsistency window the lab measures.',
        };
  }
  return s.orchestrated
    ? s.sync
      ? { title: 'Orchestrated, synchronous', text: 'The orchestrator calls the service over REST and waits for the answer before the next step.' }
      : { title: 'Orchestrated, asynchronous', text: 'The orchestrator sends a command over Kafka and moves on; the reply comes back as an event.' }
    : s.sync
      ? { title: 'A call chain', text: 'No orchestrator: the previous service calls this one directly and waits for it.' }
      : { title: 'Choreography', text: 'No orchestrator: this service reacted to the previous service’s event on Kafka.' };
}

function lessonIdea(step: SagaStep): Idea {
  switch (step.step) {
    case 'CHARGE_LESSON':
      return step.rejected
        ? { title: 'Failing before the pivot', text: 'The charge never happened, so the saga can still go back: it gives the court and the coach’s hour back.' }
        : {
            title: 'The pivot transaction',
            text: 'Before the charge every step can be compensated. After it the saga only moves forward: payouts are retried until they succeed, never undone.',
          };
    case 'PAY_OUT':
      return {
        title: 'Retriable steps',
        text: 'After the pivot, Temporal retries each payout until the bank gets through. A coach who cannot be reached delays their own money, nobody else’s.',
      };
    case 'CANCEL_LESSON':
      return {
        title: 'A cancellation is a saga too',
        text: 'Its pivot comes first: once the cancellation is accepted, every refund and reversal is retried until it is done.',
      };
    case 'CONFIRM_BOOKING':
      return { title: 'Court before money', text: 'The court is confirmed before the charge, so the charge is the last step that can still fail.' };
    default:
      return step.compensation
        ? { title: 'Compensation, not rollback', text: 'Each step committed in its own service. Undoing it is a new, opposite transaction.' }
        : { title: 'Orchestrated on Temporal', text: 'coaching-service runs the lesson as a Temporal workflow: each step is an activity with retries, and the workflow’s state survives restarts.' };
  }
}

export interface Change {
  sign: '+' | '−' | '!';
  text: string;
}

/** What the step changed in the club's data, as the "what changed" list shows it. */
export function changesOf(step: SagaStep): Change[] {
  const who = playerName(step.playerId);
  const amount = euros(step.amountCents);
  if (step.rejected) return [{ sign: '!', text: `${stepLabel(step)}: refused${reason(step)}` }];
  switch (step.step) {
    case 'HOLD_SLOT':
      return [{ sign: '+', text: 'court held (expires unless confirmed)' }];
    case 'RESERVE_QUOTA':
      return [{ sign: '+', text: 'quota reserved for 4 players' }];
    case 'CHARGE_SHARE':
    case 'CHARGE_LESSON':
      return [{ sign: '+', text: `${who} charged ${amount}` }];
    case 'CONFIRM_BOOKING':
      return [{ sign: '+', text: 'booking confirmed' }];
    case 'FAIL_BOOKING':
      return [{ sign: '−', text: 'court released' }];
    case 'REFUND_SHARE':
    case 'REFUND_LESSON':
      return [{ sign: '−', text: `${who} refunded ${amount}` }];
    case 'RELEASE_QUOTA':
      return [{ sign: '−', text: 'quota released' }];
    case 'RAIN_OUT':
      return [{ sign: '+', text: 'on the indoor waitlist' }];
    case 'MOVE_INDOORS':
      return [{ sign: '+', text: 'moved to the indoor court' }];
    case 'CANCEL_BOOKING':
      return [{ sign: '−', text: 'booking cancelled' }];
    case 'RESERVE_COACH':
      return [{ sign: '+', text: 'coach’s hour reserved' }];
    case 'PAY_OUT':
      return [{ sign: '+', text: `${payee(step)} paid ${amount}` }];
    case 'SETTLE_LESSON':
      return [{ sign: '+', text: 'lesson settled' }];
    case 'RELEASE_COACH':
      return [{ sign: '−', text: 'coach’s hour freed' }];
    case 'CANCEL_LESSON':
      return [{ sign: '+', text: step.reason === 'LATE_CANCELLATION' ? 'cancelled late: court fee kept' : 'lesson cancelled' }];
    case 'REVERSE_PAYOUT':
      return [{ sign: '−', text: `${payee(step)} payout reversed ${amount}` }];
    case 'CLOSE_LESSON':
      return [{ sign: '+', text: 'lesson closed' }];
    default:
      return [];
  }
}
