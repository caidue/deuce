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

export const SCENARIOS = [
  { id: 'PAYMENT_DECLINED', label: 'Payment declined' },
  { id: 'EVERYONE_PAYS', label: 'Everyone pays' },
  { id: 'NO_MEMBERSHIP', label: 'No membership' },
  { id: 'SLOW_PAYMENT', label: 'Slow payment' },
  { id: 'MUDDY_ROAD', label: 'Muddy road to the bank' },
  { id: 'BANK_UNREACHABLE', label: 'Bank cut off for 4 s' },
  { id: 'RAIN', label: 'Rain after booking' },
  { id: 'RUSH_HOUR', label: 'Rush hour: 12 groups, 4 courts' },
] as const;
export type Scenario = (typeof SCENARIOS)[number]['id'];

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
  | 'CANCEL_BOOKING';

export interface SagaStep {
  stepId: string;
  sagaId: string;
  sagaType: string | null;
  service: string;
  step: StepName;
  compensation: boolean;
  rejected: boolean;
  reason: string | null;
  playerId: string | null;
  amountCents: number | null;
  occurredAt: string;
}

export interface RunUpdate {
  runId: string;
  scenario: Scenario;
  sagaType: SagaType;
  status: 'QUEUED' | 'RUNNING' | 'FINISHED' | 'ABORTED';
  bookingId: string | null;
  playerIds: string[];
  outcome: 'CONFIRMED' | 'FAILED' | 'CANCELLED' | null;
  failureReason: string | null;
  invariantsHold: boolean | null;
  error: string | null;
}

/**
 * What a scenario breaks: a network fault between services (Toxiproxy), e.g. on orchestrator-to-payment, or rain on
 * the outdoor courts (link outdoor-courts, ADR 0013).
 */
export interface FaultUpdate {
  link: string;
  kind: 'LATENCY' | 'CUT' | 'RAIN';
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

export interface LiveEvent {
  type: 'step' | 'run' | 'fault' | 'gate' | 'heartbeat';
  step: SagaStep | null;
  run: RunUpdate | null;
  fault: FaultUpdate | null;
  gate?: GateUpdate | null;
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
  sagaType: SagaType;
  status: RunUpdate['status'];
  requestedAt: string;
  bookingId: string | null;
  startedAt: string | null;
  finishedAt: string | null;
  outcome: 'CONFIRMED' | 'FAILED' | 'CANCELLED' | null;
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
