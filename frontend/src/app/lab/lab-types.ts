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

/**
 * What a scenario plays: a doubles booking with the saga picked on the cube, a coach lesson (its own saga, ADR 0018), or
 * a tournament's entries (no saga, ADR 0017). Lessons and tournaments have a fixed saga type (ADR 0019).
 */
export type ScenarioKind = 'doubles' | 'lesson' | 'tournament';

export const SCENARIOS = [
  { id: 'PAYMENT_DECLINED', label: 'Payment declined', kind: 'doubles' },
  { id: 'EVERYONE_PAYS', label: 'Everyone pays', kind: 'doubles' },
  { id: 'NO_MEMBERSHIP', label: 'No membership', kind: 'doubles' },
  { id: 'SLOW_PAYMENT', label: 'Slow payment', kind: 'doubles' },
  { id: 'MUDDY_ROAD', label: 'Muddy road to the bank', kind: 'doubles' },
  { id: 'BANK_UNREACHABLE', label: 'Bank cut off for 4 s', kind: 'doubles' },
  { id: 'RAIN', label: 'Rain after booking', kind: 'doubles' },
  { id: 'RUSH_HOUR', label: 'Rush hour: 12 groups, 4 courts', kind: 'doubles' },
  { id: 'LESSON_COACH_UNREACHABLE', label: 'Lesson: coach unreachable', kind: 'lesson' },
  { id: 'LESSON_DECLINED', label: 'Lesson: card declined', kind: 'lesson' },
  { id: 'LESSON_CANCELLED', label: 'Lesson: cancelled in time', kind: 'lesson' },
  { id: 'LESSON_CANCELLED_LATE', label: 'Lesson: cancelled late (fee)', kind: 'lesson' },
  { id: 'TOURNAMENT_ENTRIES', label: 'Cup: 16 enter a draw of 8', kind: 'tournament' },
] as const;
export type Scenario = (typeof SCENARIOS)[number]['id'];

export function scenarioKind(id: Scenario): ScenarioKind {
  return SCENARIOS.find((s) => s.id === id)?.kind ?? 'doubles';
}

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
