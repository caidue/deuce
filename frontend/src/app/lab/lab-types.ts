/** The lab-service API (ADR 0011): runs, saga steps and the live stream. Mirrors the JSON of lab-service. */

/** The eight sagas of Software Architecture: The Hard Parts, by their three switches (docs/PLAN.md §5, ADR 0012). */
export const SAGAS = [
  { id: 'epic', name: 'Epic', sync: true, atomic: true, orchestrated: true, implemented: true },
  { id: 'phone-tag', name: 'Phone Tag', sync: true, atomic: true, orchestrated: false, implemented: true },
  { id: 'fairy-tale', name: 'Fairy Tale', sync: true, atomic: false, orchestrated: true, implemented: true },
  { id: 'time-travel', name: 'Time Travel', sync: true, atomic: false, orchestrated: false, implemented: true },
  { id: 'fantasy-fiction', name: 'Fantasy Fiction', sync: false, atomic: true, orchestrated: true, implemented: true },
  { id: 'horror-story', name: 'Horror Story', sync: false, atomic: true, orchestrated: false, implemented: true },
  { id: 'parallel', name: 'Parallel', sync: false, atomic: false, orchestrated: true, implemented: true },
  { id: 'anthology', name: 'Anthology', sync: false, atomic: false, orchestrated: false, implemented: true },
] as const;
export type SagaType = (typeof SAGAS)[number]['id'];
export type Saga = (typeof SAGAS)[number];

export function saga(id: SagaType): Saga {
  return SAGAS.find((s) => s.id === id) ?? SAGAS[0];
}

/** e.g. "sync · atomic · orchestrated" */
export function switches(s: Saga): string {
  return [s.sync ? 'sync' : 'async', s.atomic ? 'atomic' : 'eventual', s.orchestrated ? 'orchestrated' : 'choreographed'].join(' · ');
}

/** What each saga does, in one paragraph, and what it trades for it (docs/sagas). */
export const SAGA_NOTES: Record<SagaType, { summary: string; tradeOff: string }> = {
  epic: {
    summary:
      'The orchestrator calls every service in turn and waits for each answer. If a step fails, it compensates all ' +
      'completed steps before the client hears back, so nobody sees a half-done booking.',
    tradeOff: 'The most consistent variant, and the slowest: every call waits, and every service depends on the orchestrator.',
  },
  'phone-tag': {
    summary:
      'No orchestrator: booking-service calls player-service, which calls payment-service, which calls back. Each ' +
      'service knows the next one, and a failure unwinds along the chain.',
    tradeOff: 'No central coordinator, but latency adds up along the chain and every service is coupled to its neighbour.',
  },
  'fairy-tale': {
    summary:
      'The orchestrator calls each service synchronously, but every step commits on its own. The booking can be ' +
      'visible before every share is charged; compensations clean up a failure afterwards.',
    tradeOff: 'Simpler and faster than Epic, for a short window in which readers can see an unfinished booking.',
  },
  'time-travel': {
    summary:
      'A call chain without a coordinator and without atomicity: each service commits its step and passes the ' +
      'request on. The booking is consistent once the last call returns.',
    tradeOff: 'Responsive and simple, but nobody owns the outcome: a broken link leaves the chain half done until it heals.',
  },
  'fantasy-fiction': {
    summary:
      'The orchestrator sends its commands over Kafka, but still promises an atomic outcome: the client waits for ' +
      'an answer that comes back asynchronously.',
    tradeOff: 'Asynchronous plumbing with synchronous promises: complex, and slower than it looks.',
  },
  'horror-story': {
    summary:
      'The anti-pattern: atomic consistency demanded from asynchronous choreography. Nobody coordinates, yet every ' +
      'service must agree on the outcome before the client is told.',
    tradeOff: 'It works on a good day. With a slow payment provider the client is answered before the money settles.',
  },
  parallel: {
    summary:
      'The orchestrator sends commands over Kafka and collects the replies as they come. Steps commit independently, ' +
      'so the booking converges a moment later.',
    tradeOff: 'Fast and loosely coupled; the orchestrator still holds the state of the whole saga.',
  },
  anthology: {
    summary:
      'Pure event choreography: each service reacts to the previous service’s event on Kafka and publishes its own. ' +
      'No coordinator, no waiting.',
    tradeOff: 'The lowest coupling and the highest throughput, and the hardest to follow: which is why this lab exists.',
  },
};

/**
 * What a scenario plays: a doubles booking with the saga picked on the cube, a coach lesson (its own saga, ADR 0018), or
 * a tournament's entries (no saga, ADR 0017). Lessons and tournaments have a fixed saga type (ADR 0019).
 */
export type ScenarioKind = 'doubles' | 'lesson' | 'tournament';

export const SCENARIOS = [
  {
    id: 'EVERYONE_PAYS', label: 'Everyone pays', kind: 'doubles', icon: 'check', tag: 'happy path',
    summary: 'Four members book a doubles court and every payment goes through.',
  },
  {
    id: 'PAYMENT_DECLINED', label: 'Payment declined', kind: 'doubles', icon: 'card', tag: 'compensation',
    summary: 'The third player’s card is declined, so the saga refunds the others and releases the court.',
  },
  {
    id: 'NO_MEMBERSHIP', label: 'No membership', kind: 'doubles', icon: 'ban', tag: 'rejection',
    summary: 'The fourth player has no membership: the booking is refused before anyone is charged.',
  },
  {
    id: 'SLOW_PAYMENT', label: 'Slow payments', kind: 'doubles', icon: 'hourglass', tag: 'latency',
    summary: 'Every charge takes 1.5 s at the payment provider. The booking still succeeds, just later.',
  },
  {
    id: 'MUDDY_ROAD', label: 'Slow payment link', kind: 'doubles', icon: 'gauge', tag: 'network',
    summary: 'Toxiproxy adds 400 ms each way between the orchestrator and payment-service. Choreography does not use that link.',
  },
  {
    id: 'BANK_UNREACHABLE', label: 'Payment link cut', kind: 'doubles', icon: 'scissors', tag: 'network',
    summary: 'Toxiproxy cuts the orchestrator off from payment-service for 4 s; Temporal retries the charge until it gets through.',
  },
  {
    id: 'RAIN', label: 'Rain after booking', kind: 'doubles', icon: 'rain', tag: 'event',
    summary:
      'After the booking is confirmed it starts to rain. The match waits for the indoor court, which goes to another ' +
      'booking, so this one is cancelled and every player refunded.',
  },
  {
    id: 'RUSH_HOUR', label: 'Rush hour', kind: 'doubles', icon: 'crowd', tag: 'load',
    summary:
      'Sunday 10:00: twelve groups want four courts at once, through the gateway. Each court goes to one group; the ' +
      'others find it taken, and those who keep trying hit the rate limit.',
  },
  {
    id: 'LESSON_COACH_UNREACHABLE', label: 'Coach unreachable', kind: 'lesson', icon: 'alert', tag: 'retry',
    summary:
      'The bank cannot reach coach Mila for 6 s after the lesson is booked. The lesson stays booked, the club is paid ' +
      'at once, and the coach’s payout is retried until it arrives.',
  },
  {
    id: 'LESSON_DECLINED', label: 'Card declined', kind: 'lesson', icon: 'card', tag: 'compensation',
    summary: 'The student’s card is declined after the court was confirmed. The court is given back; nobody was paid, so nothing is refunded.',
  },
  {
    id: 'LESSON_CANCELLED', label: 'Cancelled in time', kind: 'lesson', icon: 'calendarX', tag: 'cancellation',
    summary:
      'A settled lesson is cancelled in time. The student is refunded at once; the payouts are taken back, the coach’s ' +
      'as soon as the bank reaches them.',
  },
  {
    id: 'LESSON_CANCELLED_LATE', label: 'Cancelled late', kind: 'lesson', icon: 'clock', tag: 'fee',
    summary: 'Cancelled within 24 hours: the club keeps its court fee, the student gets the rest back, and only the coach’s payout is reversed.',
  },
  {
    id: 'TOURNAMENT_ENTRIES', label: 'Cup entries', kind: 'tournament', icon: 'trophy', tag: 'concurrency',
    summary:
      'Sixteen members enter a club cup at once. The eight best ratings get in, whatever order they arrive in; then ' +
      'the top seed withdraws and the first on the waitlist moves up.',
  },
] as const;
export type Scenario = (typeof SCENARIOS)[number]['id'];
export type ScenarioInfo = (typeof SCENARIOS)[number];

export function scenarioKind(id: Scenario): ScenarioKind {
  return SCENARIOS.find((s) => s.id === id)?.kind ?? 'doubles';
}

export function scenarioInfo(id: Scenario): ScenarioInfo {
  return SCENARIOS.find((s) => s.id === id) ?? SCENARIOS[0];
}

export const KINDS: { kind: ScenarioKind; title: string; summary: string }[] = [
  { kind: 'doubles', title: 'Doubles booking', summary: 'Four players share a court and its cost. Runs with any of the eight sagas.' },
  { kind: 'lesson', title: 'Coach lesson', summary: 'A student, a coach and a court: a pivot saga on Temporal.' },
  { kind: 'tournament', title: 'Tournament', summary: 'Entries race for a draw of eight. No saga: a row lock decides.' },
];

/** Runs recorded with the lab against the real services; they play without a backend (public/replays). */
export const RECORDINGS: { file: string; scenario: Scenario; sagaType: RunType; label: string }[] = [
  { file: 'payment-declined-epic.json', scenario: 'PAYMENT_DECLINED', sagaType: 'epic', label: 'Payment declined · Epic' },
  { file: 'payment-declined-anthology.json', scenario: 'PAYMENT_DECLINED', sagaType: 'anthology', label: 'Payment declined · Anthology' },
  { file: 'bank-cut-off-epic.json', scenario: 'BANK_UNREACHABLE', sagaType: 'epic', label: 'Payment link cut · Epic' },
  { file: 'lesson-coach-unreachable.json', scenario: 'LESSON_COACH_UNREACHABLE', sagaType: 'lesson', label: 'Lesson · coach unreachable' },
  { file: 'lesson-cancelled.json', scenario: 'LESSON_CANCELLED', sagaType: 'lesson', label: 'Lesson · cancelled in time' },
  { file: 'cup-entries.json', scenario: 'TOURNAMENT_ENTRIES', sagaType: 'tournament', label: 'Cup · 16 enter a draw of 8' },
];

/** The saga type of a run: a doubles variant, or the fixed type of a lesson or tournament run. */
export type RunType = SagaType | 'lesson' | 'tournament';

export type StepName =
  | 'HOLD_SLOT'
  | 'RESERVE_QUOTA'
  | 'CHARGE_SHARE'
  | 'CONFIRM_BOOKING'
  | 'FAIL_BOOKING'
  | 'RELEASE_QUOTA'
  | 'REFUND_SHARE'
  | 'RAIN_OUT'
  | 'MOVE_INDOORS'
  | 'CANCEL_BOOKING'
  // Lessons (ADR 0018), reported by coaching-service
  | 'RESERVE_COACH'
  | 'CHARGE_LESSON'
  | 'PAY_OUT'
  | 'SETTLE_LESSON'
  | 'RELEASE_COACH'
  // A lesson's cancellation (ADR 0021)
  | 'CANCEL_LESSON'
  | 'REFUND_LESSON'
  | 'REVERSE_PAYOUT'
  | 'CLOSE_LESSON';

export interface SagaStep {
  stepId: string;
  sagaId: string;
  sagaType: string | null;
  service: string;
  /** SagaStep.v2 names steps freely (ADR 0019); the UI knows these and shows others as they are. */
  step: StepName;
  compensation: boolean;
  rejected: boolean;
  reason: string | null;
  playerId: string | null;
  amountCents: number | null;
  occurredAt: string;
}

/** CONFIRMED, FAILED or CANCELLED (rain) for doubles; SETTLED, FAILED or REFUNDED for a lesson; DRAWN for a tournament. */
export type Outcome = 'CONFIRMED' | 'FAILED' | 'CANCELLED' | 'SETTLED' | 'REFUNDED' | 'DRAWN';

export interface RunUpdate {
  runId: string;
  scenario: Scenario;
  sagaType: RunType;
  status: 'QUEUED' | 'RUNNING' | 'FINISHED' | 'ABORTED';
  /** The followed saga: the doubles booking, the lesson, or the tournament. */
  bookingId: string | null;
  playerIds: string[];
  outcome: Outcome | null;
  failureReason: string | null;
  invariantsHold: boolean | null;
  error: string | null;
}

/**
 * What a scenario breaks: a network fault between services (Toxiproxy), e.g. on orchestrator-to-payment, rain on the
 * outdoor courts (link outdoor-courts, ADR 0013), or a payee the bank cannot reach (link coach:mila, ADR 0019).
 */
export interface FaultUpdate {
  link: string;
  kind: 'LATENCY' | 'CUT' | 'RAIN' | 'UNREACHABLE';
  millis: number;
  active: boolean;
}

/**
 * The gateway answered one booking attempt in a rush (ADR 0014): 201/202 the group got the court, 409 it was taken,
 * 429 the gate turned the player back.
 */
export interface GateUpdate {
  playerId: string;
  courtId: string;
  status: number;
}

/** One place on a tournament's entry list. */
export interface BoardPlace {
  playerId: string;
  rating: number;
}

/**
 * A tournament's entry list after one change (ADR 0017, ADR 0019): draw and waitlist best first, and what just happened
 * to {@code playerId}: IN_DRAW, WAITLISTED or WITHDRAWN (OPEN for the empty list).
 */
export interface BoardUpdate {
  name: string;
  drawSize: number;
  draw: BoardPlace[];
  waitlist: BoardPlace[];
  playerId: string | null;
  change: string;
}

export interface LiveEvent {
  type: 'step' | 'run' | 'fault' | 'gate' | 'board' | 'heartbeat';
  step: SagaStep | null;
  run: RunUpdate | null;
  fault: FaultUpdate | null;
  gate?: GateUpdate | null;
  board?: BoardUpdate | null;
  at: string;
}

/** What the gate answered so far in a rush. */
export interface GateTally {
  passed: number;
  taken: number;
  turnedBack: number;
}

export interface Invariant {
  name: string;
  holds: boolean;
  detail: string;
}

export interface Metrics {
  latencyMillis: number;
  inconsistencyWindowMillis: number;
  settledAfterMillis: number;
  steps: number;
  compensations: number;
  services: number;
}

export interface RunView {
  id: string;
  scenario: Scenario;
  sagaType: RunType;
  status: RunUpdate['status'];
  requestedAt: string;
  bookingId: string | null;
  startedAt: string | null;
  finishedAt: string | null;
  outcome: Outcome | null;
  failureReason: string | null;
  error: string | null;
  invariants: Invariant[];
  metrics: Metrics | null;
  /** The run's network faults and when they were active. Older recordings have none. */
  faults?: FaultWindow[];
}

export interface FaultWindow {
  link: string;
  kind: FaultUpdate['kind'];
  millis: number;
  startedAt: string;
  endedAt: string;
}

/** GET /lab/runs/{id}: a run with all steps of its saga. Also the replay file format. */
export interface RunRecording {
  version: 1;
  run: RunView;
  steps: SagaStep[];
  /** A tournament run's entry lists, in order (ADR 0020). Absent in older recordings, empty for other runs. */
  boards?: RecordedBoard[];
}

export interface RecordedBoard extends BoardUpdate {
  at: string;
}

/** GET /lab/comparison: finished runs of one saga in one scenario, aggregated. */
export interface ComparisonRow {
  sagaType: SagaType;
  scenario: Scenario;
  runs: number;
  medianLatencyMillis: number;
  medianInconsistencyWindowMillis: number;
  medianSteps: number;
  medianCompensations: number;
  confirmed: number;
  failed: number;
  brokenRuns: number;
}
