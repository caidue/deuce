import { DestroyRef, Injectable, computed, inject, signal } from '@angular/core';
import { LabApi } from './lab-api';
import {
  BoardUpdate,
  FaultUpdate,
  FaultWindow,
  GateTally,
  GateUpdate,
  LiveEvent,
  RunRecording,
  RunType,
  RunUpdate,
  RunView,
  SagaStep,
  SagaType,
  Scenario,
  scenarioKind,
} from './lab-types';
import { narrate, narrateBoard, playerName } from './narration';

/** A step as the UI plays it: with the real time since the saga's first step. */
export interface PlayedStep {
  step: SagaStep;
  sinceStartMillis: number;
  sagaType: RunType;
}

export type Mode = 'live' | 'replay';

/** Real sagas take milliseconds; the UI plays one step per beat so you can follow it (time dilation). */
export const BEAT_MILLIS = 1100;
/** Sixteen entries answer within a second; the board shows one change per board beat, so the moves can be followed. */
export const BOARD_BEAT_MILLIS = 650;

/**
 * The state of the lab panels and the world: which saga is followed, the steps played so far, the latest run.
 *
 * Steps arrive in bursts and from several services, so they are queued in the order they happened and played one
 * per beat. The world listens through {@link onPlayed}; panels read the signals.
 */
@Injectable({ providedIn: 'root' })
export class SagaLab {
  private readonly api = inject(LabApi);

  readonly connected = signal(false);
  readonly mode = signal<Mode>('live');
  readonly followed = signal<string | null>(null);
  readonly played = signal<PlayedStep[]>([]);
  readonly message = signal(IDLE_MESSAGE);
  readonly run = signal<RunUpdate | null>(null);
  readonly result = signal<RunView | null>(null);
  /** Faults active right now, by link. The world draws them (mud, fence, rain). */
  readonly faults = signal<FaultUpdate[]>([]);
  /** Rush hour (ADR 0014): what the gateway answered so far; null outside a rush. */
  readonly gate = signal<GateTally | null>(null);
  /** Tournament runs (ADR 0019): the entry list as tournament-service showed it last; null outside one. */
  readonly board = signal<BoardUpdate | null>(null);
  /** The board before the last change, so the UI can mark who moved up or down. */
  readonly previousBoard = signal<BoardUpdate | null>(null);
  readonly busy = computed(() => {
    const status = this.run()?.status;
    return status === 'QUEUED' || status === 'RUNNING';
  });
  /** The scenario and saga picked in the setup panel. */
  readonly scenario = signal<Scenario>('PAYMENT_DECLINED');
  readonly sagaType = signal<SagaType>('epic');
  /** The saga type a run of the picked scenario uses: the picked variant, or the lesson's or tournament's own. */
  readonly runType = computed<RunType>(() => {
    const kind = scenarioKind(this.scenario());
    return kind === 'doubles' ? this.sagaType() : kind;
  });
  /** Steps that arrived and wait for their beat. */
  readonly queued = signal(0);
  /** A run is going, or its steps are still being played. */
  readonly playing = computed(() => this.busy() || this.queued() > 0);
  /** Counts fresh starts (a new run, a new saga followed, a new pick); the map clears itself when it changes. */
  readonly epoch = signal(0);
  /** The step picked on the timeline; null follows the latest one. */
  readonly focused = signal<string | null>(null);
  readonly current = computed(() => {
    const steps = this.played();
    return steps.find((p) => p.step.stepId === this.focused()) ?? steps.at(-1) ?? null;
  });

  private readonly queue: SagaStep[] = [];
  private readonly boards: BoardUpdate[] = [];
  private boardTimer?: ReturnType<typeof setInterval>;
  /**
   * Live faults that arrived while steps from before them still wait to be played: the world shows them in the
   * order things happened (rain falls after the booking was confirmed, not while the charges are still animated).
   */
  private readonly pendingFaults: { fault: FaultUpdate; at: number }[] = [];
  private readonly listeners: ((step: PlayedStep) => void)[] = [];
  private readonly gateListeners: ((update: GateUpdate) => void)[] = [];
  /** The latest steps of sagas nobody follows, so the lab's run can be followed after its steps arrived. */
  private readonly unfollowed = new Map<string, SagaStep[]>();
  private readonly sagaTypes = new Map<string, RunType>();
  private pendingResult: RunView | null = null;
  /** Replay only: when the recorded run's network faults were active. */
  private replayFaults: FaultWindow[] = [];
  private timer?: ReturnType<typeof setInterval>;
  private closeStream?: () => void;

  constructor() {
    inject(DestroyRef).onDestroy(() => this.disconnect());
  }

  connect(): void {
    this.closeStream ??= this.api.stream(
      (event) => this.receive(event),
      (connected) => this.connected.set(connected),
    );
    this.timer ??= setInterval(() => this.beat(), BEAT_MILLIS);
    this.boardTimer ??= setInterval(() => this.boardBeat(), BOARD_BEAT_MILLIS);
  }

  disconnect(): void {
    this.closeStream?.();
    this.closeStream = undefined;
    clearInterval(this.timer);
    this.timer = undefined;
    clearInterval(this.boardTimer);
    this.boardTimer = undefined;
  }

  /** Picks a scenario or a saga in the setup panel; the map and panels start over for it. Ignored while a run plays. */
  select(scenario: Scenario, sagaType: SagaType = this.sagaType()): void {
    if (this.playing()) return;
    this.scenario.set(scenario);
    this.sagaType.set(sagaType);
    this.clear();
    this.message.set(IDLE_MESSAGE);
  }

  /** Starts a lab run of the picked scenario and saga. */
  async start(scenario: Scenario = this.scenario(), sagaType: RunType = this.runType()): Promise<void> {
    this.mode.set('live');
    this.showing(scenario, sagaType);
    this.clear();
    this.message.set(`Starting a run: ${scenario.replaceAll('_', ' ').toLowerCase()}, ${sagaType}…`);
    try {
      await this.api.startRun(scenario, sagaType);
    } catch {
      this.message.set('lab-service does not answer, so live runs are off. Recorded runs still play.');
    }
  }

  /** Plays a recorded run (GET /lab/runs/{id} or a replay file) through the same path as live steps. */
  replay(recording: RunRecording): void {
    this.mode.set('replay');
    const saga = recording.run.bookingId;
    this.showing(recording.run.scenario, recording.run.sagaType);
    this.run.set(null);
    this.clear();
    this.message.set('Playing a recorded run.');
    if (!saga) return;
    this.sagaTypes.set(saga, recording.run.sagaType);
    this.replayFaults = recording.run.faults ?? [];
    this.faults.set([]);
    this.follow(saga);
    recording.steps.forEach((step) => this.enqueue(step));
    // A tournament run has no saga steps; its entry board plays back one change per board beat (ADR 0020).
    this.boards.push(...(recording.boards ?? []));
    this.pendingResult = recording.run;
  }

  onPlayed(listener: (step: PlayedStep) => void): () => void {
    this.listeners.push(listener);
    return () => this.listeners.splice(this.listeners.indexOf(listener), 1);
  }

  /** The world draws every answer of the gate as it comes (rush hour); returns the unsubscribe function. */
  onGate(listener: (update: GateUpdate) => void): () => void {
    this.gateListeners.push(listener);
    return () => this.gateListeners.splice(this.gateListeners.indexOf(listener), 1);
  }

  /** Visible for tests: one beat of the playback. */
  beat(): void {
    this.applyFaultsBefore(this.queue[0]);
    const step = this.queue.shift();
    this.queued.set(this.queue.length);
    if (!step) {
      this.showResultWhenDone();
      return;
    }
    const at = Date.parse(step.occurredAt);
    const played: PlayedStep = {
      step,
      sinceStartMillis: 0,
      sagaType: this.sagaTypes.get(step.sagaId) ?? (step.sagaType as RunType) ?? 'epic',
    };
    // The world plays steps as they arrive, but the list shows when they happened: telemetry can arrive late (a
    // Horror Story's charges commit after the booking already failed).
    this.played.update((steps) => chronological([...steps, played]));
    played.sinceStartMillis = this.played().find((p) => p.step.stepId === step.stepId)?.sinceStartMillis ?? 0;
    this.message.set(narrate(step));
    if (this.mode() === 'replay') this.showRecordedFaults(at);
    this.listeners.forEach((listener) => listener(played));
  }

  /** Visible for tests: one beat of the entry board, which shows the next change of the list. */
  boardBeat(): void {
    if (this.mode() === 'replay' && this.queue.length) return;   // a replay plays its steps first
    const next = this.boards.shift();
    if (!next) return;
    this.previousBoard.set(this.board());
    this.board.set(next);
    this.message.set(narrateBoard(next));
  }

  /** Visible for tests: one message of the live stream. */
  receive(event: LiveEvent): void {
    if (this.mode() !== 'live') return;
    if (event.type === 'step' && event.step) {
      const step = event.step;
      if (step.sagaType) this.sagaTypes.set(step.sagaId, step.sagaType as RunType);
      // A new saga starts with its first step (a doubles booking's hold, a lesson's coach): follow the newest one.
      // While a run is going, its booking is the one to follow; otherwise the newest saga.
      const runsSaga = this.run()?.status === 'RUNNING' && this.run()?.bookingId === this.followed();
      if (startsASaga(step) && step.sagaId !== this.followed() && !runsSaga) this.follow(step.sagaId);
      if (step.sagaId === this.followed()) this.enqueue(step);
      else this.remember(step);
    }
    if (event.type === 'gate' && event.gate) {
      const update = event.gate;
      const tally = this.gate() ?? { passed: 0, taken: 0, turnedBack: 0 };
      this.gate.set({
        passed: tally.passed + (update.status === 201 || update.status === 202 || update.status === 504 ? 1 : 0),
        taken: tally.taken + (update.status === 409 ? 1 : 0),
        turnedBack: tally.turnedBack + (update.status === 429 ? 1 : 0),
      });
      const now = this.gate()!;
      this.message.set(
        `Rush hour: ${now.passed} groups got a court, ${now.taken} found theirs taken, ${now.turnedBack} were turned back by the rate limit.`,
      );
      this.gateListeners.forEach((listener) => listener(update));
    }
    if (event.type === 'board' && event.board) {
      this.boards.push(event.board);
    }
    if (event.type === 'fault' && event.fault) {
      const at = Date.parse(event.at);
      if (this.queue.some((s) => Date.parse(s.occurredAt) < at)) {
        this.pendingFaults.push({ fault: event.fault, at });
      } else {
        this.applyFault(event.fault);
      }
    }
    if (event.type === 'run' && event.run) {
      this.run.set(event.run);
      if (event.run.status === 'QUEUED' || event.run.status === 'RUNNING') this.showing(event.run.scenario, event.run.sagaType);
      // In a rush several sagas start at once; the run says which one it follows.
      const saga = event.run.bookingId;
      if (event.run.status === 'RUNNING' && saga && saga !== this.followed() && event.run.sagaType !== 'tournament') {
        this.follow(saga);
      }
      if (event.run.status === 'FINISHED' || event.run.status === 'ABORTED') {
        void this.api.recording(event.run.runId).then((recording) => (this.pendingResult = recording.run));
      }
    }
  }

  private applyFault(fault: FaultUpdate): void {
    this.faults.update((all) => [...all.filter((f) => f.link !== fault.link), ...(fault.active ? [fault] : [])]);
    this.message.set(faultMessage(fault));
  }

  /** Applies the waiting faults that happened before the next step (all of them when nothing waits). */
  private applyFaultsBefore(next: SagaStep | undefined): void {
    const until = next ? Date.parse(next.occurredAt) : Infinity;
    while (this.pendingFaults.length && this.pendingFaults[0].at <= until) {
      this.applyFault(this.pendingFaults.shift()!.fault);
    }
  }

  private remember(step: SagaStep): void {
    this.unfollowed.set(step.sagaId, [...(this.unfollowed.get(step.sagaId) ?? []), step]);
    if (this.unfollowed.size > 50) this.unfollowed.delete(this.unfollowed.keys().next().value!);
  }

  private follow(sagaId: string): void {
    this.applyFaultsBefore(undefined);
    this.followed.set(sagaId);
    this.queue.length = 0;
    this.queued.set(0);
    this.played.set([]);
    this.focused.set(null);
    this.epoch.update((n) => n + 1);
    // Steps of this saga that came before it was followed (a lesson's first steps arrive before its run).
    (this.unfollowed.get(sagaId) ?? []).forEach((s) => this.enqueue(s));
    this.unfollowed.delete(sagaId);
  }

  /** Keeps the queue in the order the steps happened; services report independently. */
  private enqueue(step: SagaStep): void {
    if (this.queue.some((s) => s.stepId === step.stepId)) return;
    const at = Date.parse(step.occurredAt);
    const index = this.queue.findIndex((s) => Date.parse(s.occurredAt) > at);
    this.queue.splice(index < 0 ? this.queue.length : index, 0, step);
    this.queued.set(this.queue.length);
  }

  /** Empties the map and the panels for the next run. */
  private clear(): void {
    this.result.set(null);
    this.gate.set(null);
    this.board.set(null);
    this.previousBoard.set(null);
    this.boards.length = 0;
    this.played.set([]);
    this.focused.set(null);
    this.faults.set([]);
    this.pendingResult = null;
    this.epoch.update((n) => n + 1);
  }

  /** Shows the setup of a run that plays: its scenario and, for a doubles run, its saga. */
  private showing(scenario: Scenario, sagaType: RunType): void {
    this.scenario.set(scenario);
    if (sagaType !== 'lesson' && sagaType !== 'tournament') this.sagaType.set(sagaType);
  }

  /** A recorded fault is shown while the replayed steps happened inside its window. */
  private showRecordedFaults(at: number): void {
    this.faults.set(
      this.replayFaults
        .filter((w) => Date.parse(w.startedAt) <= at && at < Date.parse(w.endedAt))
        .map((w) => ({ link: w.link, kind: w.kind, millis: w.millis, active: true })),
    );
  }

  private showResultWhenDone(): void {
    if (this.mode() === 'replay' && this.queue.length === 0) this.faults.set([]);
    const result = this.pendingResult;
    const followedHere = result?.sagaType === 'tournament' || !result?.bookingId || result.bookingId === this.followed();
    if (!result || !followedHere || this.boards.length) return;   // a tournament's result comes after its last board
    this.pendingResult = null;
    this.result.set(result);
    if (result.status === 'ABORTED') {
      this.message.set(`The run was aborted: ${result.error}`);
    } else {
      const ok = result.invariants.every((i) => i.holds);
      const outcome = result.sagaType === 'lesson' && result.outcome === 'FAILED' ? 'NO_LESSON' : (result.outcome ?? 'FAILED');
      this.message.set(`${OUTCOME_MESSAGES[outcome]} ${ok ? 'Every invariant holds.' : 'An invariant is broken.'}`);
    }
  }
}

export const IDLE_MESSAGE =
  'Pick a scenario and a saga, then run it live or watch a recording. Hover any component on the map to see what it does.';

const OUTCOME_MESSAGES = {
  CONFIRMED: 'Booked.',
  FAILED: 'No booking, and nothing left behind.',
  CANCELLED: 'Rained off and refunded.',
  SETTLED: 'Lesson booked: coach and club are paid.',
  NO_LESSON: 'No lesson, and nothing to refund.',
  REFUNDED: 'Cancelled: everyone has their money back.',
  DRAWN: 'The draw is made.',
} as const;

/** The first step a saga reports: a doubles booking's hold, or a lesson's coach (ADR 0018). */
function startsASaga(step: SagaStep): boolean {
  return step.sagaType === 'lesson' ? step.step === 'RESERVE_COACH' : step.step === 'HOLD_SLOT';
}

/** Sorted by when the steps happened, with offsets from the earliest one. */
function chronological(steps: PlayedStep[]): PlayedStep[] {
  const sorted = [...steps].sort((a, b) => Date.parse(a.step.occurredAt) - Date.parse(b.step.occurredAt));
  const first = sorted.length ? Date.parse(sorted[0].step.occurredAt) : 0;
  return sorted.map((p) => ({ ...p, sinceStartMillis: Date.parse(p.step.occurredAt) - first }));
}

export function faultMessage(fault: FaultUpdate): string {
  if (fault.kind === 'RAIN') {
    return fault.active ? 'It starts to rain on the outdoor courts.' : 'The rain is over.';
  }
  if (fault.kind === 'UNREACHABLE') {
    return fault.active
      ? `The bank cannot reach coach ${playerName(fault.link)} for a while: their payout waits and is retried.`
      : `The bank reaches coach ${playerName(fault.link)} again.`;
  }
  const link = fault.link === 'orchestrator-to-payment' ? 'the link from the orchestrator to payment-service' : fault.link;
  if (!fault.active) return `Toxiproxy restores ${link}.`;
  return fault.kind === 'CUT'
    ? `Toxiproxy cuts ${link} for ${fault.millis / 1000} s. Temporal keeps retrying.`
    : `Toxiproxy adds ${fault.millis} ms each way on ${link}.`;
}
