/** The lab-service API (ADR 0011): runs, saga steps and the live stream. Mirrors the JSON of lab-service. */

export type SagaType = 'epic' | 'anthology';

export const SCENARIOS = [
  { id: 'PAYMENT_DECLINED', label: 'Payment declined' },
  { id: 'EVERYONE_PAYS', label: 'Everyone pays' },
  { id: 'NO_MEMBERSHIP', label: 'No membership' },
  { id: 'SLOW_PAYMENT', label: 'Slow payment' },
] as const;
export type Scenario = (typeof SCENARIOS)[number]['id'];

export type StepName =
  | 'HOLD_SLOT'
  | 'RESERVE_QUOTA'
  | 'CHARGE_SHARE'
  | 'CONFIRM_BOOKING'
  | 'FAIL_BOOKING'
  | 'RELEASE_QUOTA'
  | 'REFUND_SHARE';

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
  outcome: 'CONFIRMED' | 'FAILED' | null;
  failureReason: string | null;
  invariantsHold: boolean | null;
  error: string | null;
}

export interface LiveEvent {
  type: 'step' | 'run' | 'heartbeat';
  step: SagaStep | null;
  run: RunUpdate | null;
  at: string;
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
  outcome: 'CONFIRMED' | 'FAILED' | null;
  failureReason: string | null;
  error: string | null;
  invariants: Invariant[];
  metrics: Metrics | null;
}

/** GET /lab/runs/{id}: a run with all steps of its saga. Also the replay file format. */
export interface RunRecording {
  version: 1;
  run: RunView;
  steps: SagaStep[];
}
