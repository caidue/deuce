import type { PlayedStep } from '../lab/saga-lab';
import { BoardUpdate, FaultUpdate, GateTally } from '../lab/lab-types';
import { euros, playerName } from '../lab/narration';
import { NodeId } from './topology';

/** Colours of state, packets and badges: sync calls blue, events amber, success green, refusals red, undo violet. */
export type Tone = 'neutral' | 'ok' | 'fail' | 'undo' | 'async' | 'sync';

export interface NodeState {
  text: string;
  tone: Tone;
}

export type NodeStates = Partial<Record<NodeId, NodeState>>;

/** Who a lesson pays out to (ADR 0018): the club its court fee, the coach the rest. */
export interface Payee {
  id: 'club' | 'coach';
  name: string;
  state: NodeState | null;
}

/** Steps whose outcome booking-service or coaching-service publishes through its outbox, for notification-service. */
const NOTIFYING = new Set(['CONFIRM_BOOKING', 'FAIL_BOOKING', 'RAIN_OUT', 'CANCEL_BOOKING', 'SETTLE_LESSON', 'RELEASE_COACH', 'CLOSE_LESSON']);

export function notifies(played: Pick<PlayedStep, 'step'>): boolean {
  const { step } = played;
  if (step.rejected || !NOTIFYING.has(step.step)) return false;
  return !(step.step === 'CANCEL_BOOKING' && step.sagaType === 'lesson');
}

/**
 * What each component holds after the steps played so far: the court, the quota, the money, the workflow. The map
 * shows it under each node, so a reader sees the saga's state, not only its messages.
 */
export function nodeStates(played: PlayedStep[], faults: FaultUpdate[], gate: GateTally | null, board: BoardUpdate | null): NodeStates {
  const states: NodeStates = {};
  let charged = 0;
  let refunded = 0;
  let notified = 0;
  let conductor: NodeState | null = null;
  for (const p of played) {
    const { step } = p;
    const lesson = step.sagaType === 'lesson' || p.sagaType === 'lesson';
    if (notifies(p)) notified++;
    if (!lesson && !conductor) conductor = { text: 'workflow running', tone: 'sync' };
    switch (step.step) {
      case 'HOLD_SLOT':
        states.booking = step.rejected ? { text: 'hold refused', tone: 'fail' } : { text: 'court held', tone: 'async' };
        break;
      case 'CONFIRM_BOOKING':
        states.booking = step.rejected ? { text: 'hold expired', tone: 'fail' } : { text: 'court booked', tone: 'ok' };
        if (!lesson && !step.rejected) conductor = { text: 'completed', tone: 'ok' };
        break;
      case 'FAIL_BOOKING':
        states.booking = { text: 'court released', tone: 'undo' };
        conductor = { text: 'compensated', tone: 'undo' };
        break;
      case 'RAIN_OUT':
        states.booking = { text: 'indoor waitlist', tone: 'sync' };
        break;
      case 'MOVE_INDOORS':
        states.booking = { text: 'moved indoors', tone: 'ok' };
        break;
      case 'CANCEL_BOOKING':
        states.booking = { text: lesson ? 'court released' : 'booking cancelled', tone: 'undo' };
        break;
      case 'RESERVE_QUOTA':
        states.player = step.rejected
          ? { text: `${playerName(step.playerId)}: ${(step.reason ?? 'refused').replaceAll('_', ' ').toLowerCase()}`, tone: 'fail' }
          : { text: 'quota reserved', tone: 'ok' };
        break;
      case 'RELEASE_QUOTA':
        states.player = { text: 'quota released', tone: 'undo' };
        break;
      case 'CHARGE_SHARE':
      case 'CHARGE_LESSON':
        if (step.rejected) {
          states.payment = { text: `${playerName(step.playerId)}’s card declined`, tone: 'fail' };
          if (lesson) states.coaching = { text: 'compensating', tone: 'undo' };
        } else {
          charged += step.amountCents ?? 0;
          states.payment = { text: `charged ${euros(charged)}`, tone: 'ok' };
          if (lesson) states.coaching = { text: 'past the pivot', tone: 'ok' };
        }
        break;
      case 'REFUND_SHARE':
      case 'REFUND_LESSON':
        refunded += step.amountCents ?? 0;
        states.payment = { text: `refunded ${euros(refunded)}`, tone: 'undo' };
        if (!lesson) conductor = { text: 'compensating', tone: 'undo' };
        break;
      case 'PAY_OUT':
        states.payment = { text: 'paying out', tone: 'ok' };
        break;
      case 'RESERVE_COACH':
        states.coaching = { text: 'coach reserved', tone: 'async' };
        break;
      case 'SETTLE_LESSON':
        states.coaching = { text: 'settled', tone: 'ok' };
        break;
      case 'RELEASE_COACH':
        states.coaching = { text: 'coach freed', tone: 'undo' };
        break;
      case 'CANCEL_LESSON':
        states.coaching = { text: step.reason === 'LATE_CANCELLATION' ? 'cancelled late' : 'cancelled', tone: 'undo' };
        break;
      case 'REVERSE_PAYOUT':
        states.payment = { text: 'reversing payouts', tone: 'undo' };
        break;
      case 'CLOSE_LESSON':
        states.coaching = { text: 'closed', tone: 'neutral' };
        break;
    }
  }
  if (conductor) states.orchestrator = conductor;
  if (notified) states.notification = { text: `${notified} notified`, tone: 'async' };
  if (faults.some((f) => f.kind === 'RAIN' && f.active)) states.weather = { text: 'raining', tone: 'sync' };
  if (faults.some((f) => f.kind === 'CUT' && f.active)) states.temporal = { text: 'retrying', tone: 'fail' };
  if (gate) states.gateway = { text: `${gate.passed} in · ${gate.taken} taken · ${gate.turnedBack} × 429`, tone: 'neutral' };
  if (board) {
    states.redis = { text: `draw ${board.draw.length}/${board.drawSize} · waiting ${board.waitlist.length}`, tone: 'async' };
    states.tournament = { text: board.change === 'OPEN' ? 'entries open' : `${board.draw.length + board.waitlist.length} entries`, tone: 'ok' };
    states.postgres = { text: 'one lock per cup', tone: 'neutral' };
  }
  return states;
}

/** The lesson's payees and what happened to their money. */
export function payees(played: PlayedStep[], faults: FaultUpdate[]): Payee[] {
  const state = (id: 'club' | 'coach'): NodeState | null => {
    let result: NodeState | null = null;
    for (const { step } of played) {
      const mine = id === 'club' ? step.playerId === 'club' : step.playerId?.startsWith('coach:');
      if (!mine) continue;
      if (step.step === 'PAY_OUT') result = { text: `paid ${euros(step.amountCents)}`, tone: 'ok' };
      if (step.step === 'REVERSE_PAYOUT') result = { text: `returned ${euros(step.amountCents)}`, tone: 'undo' };
    }
    if (id === 'coach' && faults.some((f) => f.kind === 'UNREACHABLE' && f.active)) {
      return { text: 'unreachable', tone: 'fail' };
    }
    return result;
  };
  return [
    { id: 'club', name: 'club', state: state('club') },
    { id: 'coach', name: 'coach Mila', state: state('coach') },
  ];
}
