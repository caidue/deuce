import { TestBed } from '@angular/core/testing';
import { LabApi } from './lab-api';
import { RunRecording, SagaStep } from './lab-types';
import { SagaLab } from './saga-lab';

const T0 = Date.parse('2026-11-26T10:00:00Z');

function step(sagaId: string, name: SagaStep['step'], millis: number, extra: Partial<SagaStep> = {}): SagaStep {
  return {
    stepId: `${sagaId}-${name}-${millis}`,
    sagaId,
    sagaType: 'anthology',
    service: 'booking-service',
    step: name,
    compensation: false,
    rejected: false,
    reason: null,
    playerId: null,
    amountCents: null,
    occurredAt: new Date(T0 + millis).toISOString(),
    ...extra,
  };
}

describe('SagaLab', () => {
  let lab: SagaLab;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [{ provide: LabApi, useValue: { recording: () => new Promise(() => {}) } }],
    });
    lab = TestBed.inject(SagaLab);
  });

  it('follows the newest saga and plays its steps in the order they happened', () => {
    const played: string[] = [];
    lab.onPlayed((p) => played.push(`${p.step.step}+${p.sinceStartMillis}`));

    lab.receive({ type: 'step', step: step('a', 'HOLD_SLOT', 0), run: null, fault: null, at: '' });
    lab.receive({ type: 'step', step: step('b', 'HOLD_SLOT', 5), run: null, fault: null, at: '' });
    lab.receive({ type: 'step', step: step('b', 'FAIL_BOOKING', 900, { compensation: true }), run: null, fault: null, at: '' });
    lab.receive({
      type: 'step',
      step: step('b', 'RESERVE_QUOTA', 300, { service: 'player-service', rejected: true, reason: 'NO_MEMBERSHIP' }),
      run: null,
      fault: null,
      at: '',
    });
    lab.receive({ type: 'step', step: step('a', 'CONFIRM_BOOKING', 400), run: null, fault: null, at: '' });
    for (let i = 0; i < 4; i++) lab.beat();

    expect(lab.followed()).toBe('b');
    expect(played).toEqual(['HOLD_SLOT+0', 'RESERVE_QUOTA+295', 'FAIL_BOOKING+895']);
    expect(lab.message()).toContain('releases the court');
  });

  it('lists late steps where they happened, not where they arrived', () => {
    lab.receive({ type: 'step', step: step('h', 'HOLD_SLOT', 0), run: null, fault: null, at: '' });
    lab.beat();
    lab.receive({ type: 'step', step: step('h', 'FAIL_BOOKING', 5000, { compensation: true }), run: null, fault: null, at: '' });
    lab.beat();
    lab.receive({
      type: 'step',
      step: step('h', 'CHARGE_SHARE', 2400, { service: 'payment-service' }),
      run: null,
      fault: null,
      at: '',
    });
    lab.beat();

    expect(lab.played().map((p) => `${p.step.step}+${p.sinceStartMillis}`)).toEqual([
      'HOLD_SLOT+0',
      'CHARGE_SHARE+2400',
      'FAIL_BOOKING+5000',
    ]);
  });

  it('keeps the active network faults and explains them', () => {
    const fault = { link: 'orchestrator-to-payment', kind: 'CUT' as const, millis: 4000, active: true };
    lab.receive({ type: 'fault', step: null, run: null, fault, at: '' });
    expect(lab.faults()).toEqual([fault]);
    expect(lab.message()).toBe('Toxiproxy cuts the link from the orchestrator to payment-service for 4 s. Temporal keeps retrying.');

    lab.receive({ type: 'fault', step: null, run: null, fault: { ...fault, active: false }, at: '' });
    expect(lab.faults()).toEqual([]);
  });

  it('announces the rain on the outdoor courts', () => {
    const rain = { link: 'outdoor-courts', kind: 'RAIN' as const, millis: 3_600_000, active: true };
    lab.receive({ type: 'fault', step: null, run: null, fault: rain, at: '' });
    expect(lab.faults()).toEqual([rain]);
    expect(lab.message()).toBe('It starts to rain on the outdoor courts.');
    lab.receive({ type: 'fault', step: null, run: null, fault: { ...rain, active: false }, at: '' });
    expect(lab.message()).toBe('The rain is over.');
  });

  it('starts the rain only after the steps from before it were played', () => {
    lab.receive({ type: 'step', step: step('r', 'HOLD_SLOT', 0), run: null, fault: null, at: '' });
    lab.receive({ type: 'step', step: step('r', 'CONFIRM_BOOKING', 400), run: null, fault: null, at: '' });
    const rain = { link: 'outdoor-courts', kind: 'RAIN' as const, millis: 3_600_000, active: true };
    lab.receive({ type: 'fault', step: null, run: null, fault: rain, at: new Date(T0 + 1000).toISOString() });
    expect(lab.faults()).toEqual([]);

    lab.beat();
    lab.beat();
    expect(lab.faults()).toEqual([]);
    lab.beat();
    expect(lab.faults()).toEqual([rain]);
  });

  it('counts the answers of the gate in a rush and follows the run\'s booking', () => {
    lab.receive({ type: 'step', step: step('w1', 'HOLD_SLOT', 0), run: null, fault: null, at: '' });
    lab.receive({ type: 'step', step: step('w2', 'HOLD_SLOT', 5), run: null, fault: null, at: '' });
    for (const status of [202, 202, 409, 409, 409, 429]) {
      lab.receive({ type: 'gate', step: null, run: null, fault: null, gate: { playerId: 'p', courtId: 'clay-1', status }, at: '' });
    }
    expect(lab.gate()).toEqual({ passed: 2, taken: 3, turnedBack: 1 });
    expect(lab.message()).toContain('1 were turned back by the rate limit');

    const run = { runId: 'r', scenario: 'RUSH_HOUR' as const, sagaType: 'anthology' as const, status: 'RUNNING' as const,
      bookingId: 'w1', playerIds: [], outcome: null, failureReason: null, invariantsHold: null, error: null };
    lab.receive({ type: 'run', step: null, run, fault: null, at: '' });
    expect(lab.followed()).toBe('w1');
    lab.receive({ type: 'step', step: step('w3', 'HOLD_SLOT', 9), run: null, fault: null, at: '' });
    expect(lab.followed()).toBe('w1');
  });

  it('shows a recorded fault while the replayed steps happened inside it', () => {
    const cut = { link: 'orchestrator-to-payment', kind: 'CUT' as const, millis: 4000 };
    lab.replay({
      version: 1,
      run: {
        id: 'run',
        scenario: 'BANK_UNREACHABLE',
        sagaType: 'epic',
        status: 'FINISHED',
        requestedAt: '',
        bookingId: 'e',
        startedAt: null,
        finishedAt: null,
        outcome: 'CONFIRMED',
        failureReason: null,
        error: null,
        invariants: [],
        metrics: null,
        faults: [{ ...cut, startedAt: new Date(T0 - 100).toISOString(), endedAt: new Date(T0 + 3900).toISOString() }],
      },
      steps: [step('e', 'HOLD_SLOT', 0), step('e', 'CHARGE_SHARE', 4500)],
    });

    lab.beat();
    expect(lab.faults()).toEqual([{ ...cut, active: true }]);
    lab.beat();
    expect(lab.faults()).toEqual([]);
  });

  it('replays a recording and shows its result when the last step was played', () => {
    const recording: RunRecording = {
      version: 1,
      run: {
        id: 'run',
        scenario: 'EVERYONE_PAYS',
        sagaType: 'epic',
        status: 'FINISHED',
        requestedAt: '',
        bookingId: 'c',
        startedAt: null,
        finishedAt: null,
        outcome: 'CONFIRMED',
        failureReason: null,
        error: null,
        invariants: [{ name: 'every share is paid', holds: true, detail: '' }],
        metrics: null,
      },
      steps: [step('c', 'CONFIRM_BOOKING', 50), step('c', 'HOLD_SLOT', 0)],
    };

    lab.replay(recording);
    lab.receive({ type: 'step', step: step('d', 'HOLD_SLOT', 0), run: null, fault: null, at: '' });   // live is paused
    lab.beat();
    lab.beat();
    expect(lab.result()).toBeNull();
    lab.beat();

    expect(lab.mode()).toBe('replay');
    expect(lab.played().map((p) => [p.step.step, p.sagaType])).toEqual([
      ['HOLD_SLOT', 'epic'],
      ['CONFIRM_BOOKING', 'epic'],
    ]);
    expect(lab.result()?.outcome).toBe('CONFIRMED');
    expect(lab.message()).toBe('Booked. Every invariant holds.');
  });

  it('follows a lesson from its first step, which arrives before the lab says which saga it runs', () => {
    const played: string[] = [];
    lab.onPlayed((p) => played.push(p.step.step));
    const lesson = { sagaType: 'lesson', service: 'coaching-service' };

    lab.receive({ type: 'step', step: step('l', 'RESERVE_COACH', 0, lesson), run: null, fault: null, at: '' });
    lab.receive({ type: 'step', step: step('l', 'HOLD_SLOT', 10, lesson), run: null, fault: null, at: '' });
    lab.receive({
      type: 'run',
      step: null,
      fault: null,
      at: '',
      run: {
        runId: 'r',
        scenario: 'LESSON_DECLINED',
        sagaType: 'lesson',
        status: 'RUNNING',
        bookingId: 'l',
        playerIds: [],
        outcome: null,
        failureReason: null,
        invariantsHold: null,
        error: null,
      },
    });
    lab.beat();
    lab.beat();

    expect(lab.followed()).toBe('l');
    expect(played).toEqual(['RESERVE_COACH', 'HOLD_SLOT']);
    expect(lab.message()).toContain('holds a court');
  });

  it('replays a tournament run from its recorded boards and shows the result after the last one', () => {
    const open = { name: 'Cup', drawSize: 8, draw: [], waitlist: [], playerId: null, change: 'OPEN', at: '' };
    const entered = { ...open, draw: [{ playerId: 'lab-1-ana', rating: 1500 }], playerId: 'lab-1-ana', change: 'IN_DRAW' };
    const recording = {
      version: 1 as const,
      steps: [],
      boards: [open, entered],
      run: {
        id: 'r',
        scenario: 'TOURNAMENT_ENTRIES' as const,
        sagaType: 'tournament' as const,
        status: 'FINISHED' as const,
        requestedAt: '',
        bookingId: 't',
        startedAt: null,
        finishedAt: null,
        outcome: 'DRAWN' as const,
        failureReason: null,
        error: null,
        invariants: [{ name: 'the best ratings are in the draw', holds: true, detail: '' }],
        metrics: null,
      },
    };

    lab.replay(recording);
    lab.beat();
    expect(lab.result()).toBeNull();   // the boards are still to come

    lab.boardBeat();
    lab.boardBeat();
    lab.beat();

    expect(lab.mode()).toBe('replay');
    expect(lab.board()?.change).toBe('IN_DRAW');
    expect(lab.result()?.outcome).toBe('DRAWN');
    expect(lab.message()).toBe('The draw is made. Every invariant holds.');
  });

  it('keeps the entry board and the one before it', () => {
    const board = { name: 'Cup', drawSize: 8, draw: [], waitlist: [], playerId: null, change: 'OPEN' };
    lab.receive({ type: 'board', board, step: null, run: null, fault: null, at: '' });
    const next = { ...board, draw: [{ playerId: 'lab-1-ana', rating: 1500 }], playerId: 'lab-1-ana', change: 'IN_DRAW' };
    lab.receive({ type: 'board', board: next, step: null, run: null, fault: null, at: '' });
    expect(lab.board()).toBeNull();   // shown one change per board beat

    lab.boardBeat();
    lab.boardBeat();

    expect(lab.board()).toEqual(next);
    expect(lab.previousBoard()).toEqual(board);
    expect(lab.message()).toBe('Ana (1500) enters and is in the draw at 1.');
  });

  it('picks a scenario and a saga only while nothing plays, and runs lessons and cups with their own saga', () => {
    lab.select('NO_MEMBERSHIP', 'anthology');
    expect([lab.scenario(), lab.runType()]).toEqual(['NO_MEMBERSHIP', 'anthology']);
    lab.select('LESSON_DECLINED');
    expect(lab.runType()).toBe('lesson');
    lab.select('TOURNAMENT_ENTRIES');
    expect(lab.runType()).toBe('tournament');

    lab.receive({ type: 'step', step: step('p', 'HOLD_SLOT', 0), run: null, fault: null, at: '' });
    expect(lab.playing()).toBe(true);
    lab.select('EVERYONE_PAYS', 'epic');
    expect(lab.scenario()).toBe('TOURNAMENT_ENTRIES');
  });

  it('shows the step picked on the timeline, or else the latest one', () => {
    lab.receive({ type: 'step', step: step('f', 'HOLD_SLOT', 0), run: null, fault: null, at: '' });
    lab.receive({ type: 'step', step: step('f', 'RESERVE_QUOTA', 10, { service: 'player-service' }), run: null, fault: null, at: '' });
    lab.beat();
    lab.beat();
    expect(lab.current()?.step.step).toBe('RESERVE_QUOTA');
    lab.focused.set(lab.played()[0].step.stepId);
    expect(lab.current()?.step.step).toBe('HOLD_SLOT');
  });

  it('follows a recording with the scenario and saga it was recorded with', () => {
    lab.replay({
      version: 1,
      run: {
        id: 'run', scenario: 'PAYMENT_DECLINED', sagaType: 'anthology', status: 'FINISHED', requestedAt: '', bookingId: 'a',
        startedAt: null, finishedAt: null, outcome: 'FAILED', failureReason: null, error: null, invariants: [], metrics: null,
      },
      steps: [step('a', 'HOLD_SLOT', 0)],
    });
    expect([lab.scenario(), lab.sagaType(), lab.queued()]).toEqual(['PAYMENT_DECLINED', 'anthology', 1]);
    lab.beat();
    expect(lab.queued()).toBe(0);
  });
});
