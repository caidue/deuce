import { Component, DestroyRef, ElementRef, computed, effect, inject, signal, untracked, viewChild } from '@angular/core';
import { saga, type SagaStep, type SagaType } from '../lab/lab-types';
import { actingService, stepLabel, stepTone } from '../lab/narration';
import { SagaLab, type PlayedStep } from '../lab/saga-lab';
import { ICONS, Icon, type IconName } from '../ui/icons';
import { COS30, Plan, Point, SIN30, UNIT, flat, length, pathOf, pointAt, prism, rounded } from './iso';
import { NodeStates, Tone, nodeStates, notifies, payees } from './stage-state';
import {
  NODES, NodeId, ORIGIN, RECORDS, SHELF, StageNode, VIEW, at, intoKafka, link, topOf, topology, viaKafka,
} from './topology';

interface NodeView {
  id: NodeId;
  node: StageNode;
  sides: { points: string; fill: string }[];
  top: string;
  outline: string;
  edges: string[];
  ring: string;
  shadow: string;
  glyph: string;
  glyphTransform: string;
  /** Where the name chip hangs, in viewBox units. */
  chip: Point;
}

interface Badge {
  id: number;
  x: number;
  y: number;
  tone: Tone;
  icon: IconName;
  text: string;
}

interface Tween {
  el: SVGGElement;
  route: Point[];
  start: number;
  duration: number;
  marks: { at: number; fn: () => void; done?: boolean }[];
  done: () => void;
}

/** Where a payee's chip sits next to payment-service in a lesson. */
const PAYEE_AT: Record<'club' | 'coach', Point> = { club: { x: 672, y: 438 }, coach: { x: 806, y: 438 } };
/** Where the tournament's and lesson's steps happen; doubles steps happen in the reporting service. */
const SERVICE_NODE: Record<string, NodeId> = {
  'booking-service': 'booking',
  'player-service': 'player',
  'payment-service': 'payment',
  'coaching-service': 'coaching',
};

const TONE_ICON: Record<string, IconName> = { forward: 'check', rejected: 'x', compensation: 'undo', pivot: 'diamond' };
const TONE_OF_STEP: Record<string, Tone> = { forward: 'ok', rejected: 'fail', compensation: 'undo', pivot: 'neutral' };

/** The node where a step happens: lessons are reported by coaching-service but happen at the court or the bank. */
export function nodeOf(step: SagaStep): NodeId {
  return SERVICE_NODE[actingService(step)] ?? 'booking';
}

/**
 * The isometric system map, driven by the steps the lab plays (docs/VISUAL_DESIGN.md). Each played step becomes one
 * animation: a REST call travels on the floor (blue, with its answer coming back when the caller waits), an event
 * rises into the Kafka log and drops into its consumer (amber), compensations travel violet, refusals answer red.
 */
@Component({
  selector: 'deuce-system-stage',
  imports: [Icon],
  template: `
    <div class="frame" [style.aspect-ratio]="aspect">
      <svg class="map" [attr.viewBox]="viewBox" role="img" [attr.aria-label]="label()">
        <defs>
          <pattern id="iso-grid" width="51.96" height="30" patternUnits="userSpaceOnUse" [attr.patternTransform]="gridShift">
            <path d="M0 0 L51.96 30 M51.96 0 L0 30" class="grid" />
          </pattern>
          <linearGradient id="sheen" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#fff" stop-opacity=".75" />
            <stop offset="1" stop-color="#fff" stop-opacity="0" />
          </linearGradient>
          <radialGradient id="floor-fade" cx=".5" cy=".46" r=".64">
            <stop offset=".5" class="fade" stop-opacity="0" />
            <stop offset="1" class="fade" stop-opacity="1" />
          </radialGradient>
          <filter id="blur" x="-20%" y="-20%" width="140%" height="140%"><feGaussianBlur stdDeviation="5" /></filter>
        </defs>

        <rect [attr.x]="view.x" [attr.y]="view.y" [attr.width]="view.width" [attr.height]="view.height" fill="url(#iso-grid)" />
        <rect [attr.x]="view.x" [attr.y]="view.y" [attr.width]="view.width" [attr.height]="view.height" fill="url(#floor-fade)" />

        <!-- the Kafka shelf floats: its shadow falls behind the services -->
        <rect class="shelf-shadow" [attr.x]="shelf.x1 + 20" [attr.y]="shelf.y + 70" [attr.width]="shelf.x2 - shelf.x1 - 40"
              height="16" rx="8" filter="url(#blur)" />

        @for (n of nodes; track n.id) {
          <path class="shadow" [class.shown]="topo().nodes.has(n.id)" [attr.d]="n.shadow" filter="url(#blur)" />
        }

        <g class="links">
          @for (l of links(); track l.id) {
            <path class="link" [attr.d]="l.d" [attr.data-kind]="l.kind" [class.slow]="l.slow" [class.cut]="l.cut" />
          }
        </g>

        @for (n of nodes; track n.id; let i = $index) {
          <g class="node" [class.shown]="topo().nodes.has(n.id)" [attr.data-node]="n.id" [style.--i]="i"
             [class.current]="current()?.node === n.id" [attr.data-tone]="current()?.node === n.id ? current()?.tone : null"
             (pointerenter)="hovered.set(n.id)" (pointerleave)="hovered.set(null)">
            <path class="ring" [attr.d]="n.ring" />
            <path class="pulse" [attr.data-pulse]="n.id" [attr.d]="n.ring" />
            <g class="body" [attr.data-body]="n.id">
              @for (f of n.sides; track $index) {
                <polygon [attr.points]="f.points" [attr.fill]="f.fill" [attr.stroke]="f.fill" stroke-width=".6" />
              }
              <polygon [attr.points]="n.top" [attr.fill]="n.node.theme.top" />
              <polygon class="sheen" [attr.points]="n.top" fill="url(#sheen)" />
              @for (e of n.edges; track $index) {
                <path class="edge" [attr.d]="e" />
              }
              <polygon class="outline" [attr.points]="n.outline" />
              <polygon class="top-line" [attr.points]="n.top" />
              <path class="glyph" [attr.d]="n.glyph" [attr.transform]="n.glyphTransform" />
            </g>
          </g>
        }

        <g class="kafka">
          @for (p of pipes(); track p.id) {
            <path class="pipe" [attr.d]="p.d" />
            <circle class="port" [attr.cx]="p.x" [attr.cy]="p.y" r="3.2" />
          }
          <g class="shelf">
            <rect [attr.x]="shelf.x1" [attr.y]="shelf.y - shelf.depth" [attr.width]="shelf.x2 - shelf.x1"
                  [attr.height]="shelf.depth" rx="5" class="shelf-top" />
            <rect [attr.x]="shelf.x1" [attr.y]="shelf.y" [attr.width]="shelf.x2 - shelf.x1"
                  [attr.height]="shelf.thickness" rx="3" class="shelf-front" />
            @for (r of recordViews(); track $index) {
              <g class="record" [attr.data-tone]="r.tone" [class.head]="r.head">
                <polygon [attr.points]="r.left" class="r-left" />
                <polygon [attr.points]="r.right" class="r-right" />
                <polygon [attr.points]="r.top" class="r-top" />
                <polygon [attr.points]="r.outline" class="r-outline" />
              </g>
            }
          </g>
        </g>

        @if (raining()) {
          <g class="rain">
            @for (d of drops; track $index) {
              <line [attr.x1]="d.x" [attr.y1]="d.y" [attr.x2]="d.x - 5" [attr.y2]="d.y + 14" [style.animation-delay.ms]="d.delay" />
            }
          </g>
        }

        <g #packets class="packets"></g>
      </svg>

      <div class="overlay">
        <div class="kafka-label" [style.left.%]="px(shelf.x1 + 4)" [style.top.%]="py(shelf.y - shelf.depth - 20)">
          <deuce-icon name="layers" [size]="13" /> kafka <span>· append-only log, one record per event</span>
        </div>

        @for (n of nodes; track n.id) {
          @if (topo().nodes.has(n.id)) {
            <div class="chip" [style.left.%]="px(n.chip.x)" [style.top.%]="py(n.chip.y)" [class.lit]="current()?.node === n.id">
              <span class="name">{{ n.node.name }}</span>
              @if (states()[n.id]; as s) {
                <span class="state" [attr.data-tone]="s.tone">{{ s.text }}</span>
              }
            </div>
          }
        }

        @if (lesson()) {
          @for (p of payeeList(); track p.id) {
            <div class="chip payee" [style.left.%]="px(payeeAt[p.id].x)" [style.top.%]="py(payeeAt[p.id].y)">
              <span class="name"><deuce-icon name="coins" [size]="12" /> {{ p.name }}</span>
              @if (p.state; as s) {
                <span class="state" [attr.data-tone]="s.tone">{{ s.text }}</span>
              }
            </div>
          }
        }

        @if (faultChip(); as f) {
          <div class="fault" [attr.data-kind]="f.kind" [style.left.%]="px(f.x)" [style.top.%]="py(f.y)">
            <deuce-icon [name]="f.icon" [size]="12" /> {{ f.text }}
          </div>
        }

        @for (b of badges(); track b.id) {
          <div class="badge" [attr.data-tone]="b.tone" [style.left.%]="px(b.x)" [style.top.%]="py(b.y)">
            <span class="dot"><deuce-icon [name]="b.icon" [size]="11" /></span>{{ b.text }}
          </div>
        }

        @if (hoveredNode(); as h) {
          <div class="tip" [style.left.%]="px(h.x)" [style.top.%]="py(h.y)">
            <strong>{{ h.node.service }}</strong>
            <span>{{ h.node.role }}</span>
            <code>{{ h.node.tech }}</code>
          </div>
        }
      </div>
    </div>
  `,
  styleUrl: './system-stage.css',
})
export class SystemStage {
  private readonly lab = inject(SagaLab);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly packetLayer = viewChild<ElementRef<SVGGElement>>('packets');

  protected readonly view = VIEW;
  protected readonly viewBox = `${VIEW.x} ${VIEW.y} ${VIEW.width} ${VIEW.height}`;
  protected readonly aspect = `${VIEW.width} / ${VIEW.height}`;
  protected readonly shelf = SHELF;
  protected readonly payeeAt = PAYEE_AT;
  protected readonly gridShift = `translate(${ORIGIN.x} ${ORIGIN.y})`;
  protected readonly nodes: NodeView[] = NODES.map(nodeView).sort((a, b) => at(a.id).y - at(b.id).y);
  /** Rain over the outdoor courts, which booking-service keeps: around its node. */
  protected readonly drops = Array.from({ length: 34 }, (_, i) => {
    const b = at('booking');
    return { x: b.x - 120 + ((i * 47) % 250), y: b.y - 150 + ((i * 31) % 130), delay: (i * 113) % 900 };
  });

  protected readonly topo = computed(() => topology(this.lab.scenario(), this.lab.runType()));
  protected readonly lesson = computed(() => this.lab.runType() === 'lesson');
  protected readonly label = computed(
    () => `System map: ${[...this.topo().nodes].map((id) => NODES.find((n) => n.id === id)?.service).join(', ')}`,
  );
  protected readonly states = computed<NodeStates>(() =>
    nodeStates(this.lab.played(), this.lab.faults(), this.lab.gate(), this.lab.board()),
  );
  protected readonly payeeList = computed(() => payees(this.lab.played(), this.lab.faults()));
  protected readonly raining = computed(() => this.lab.faults().some((f) => f.kind === 'RAIN' && f.active));
  protected readonly hovered = signal<NodeId | null>(null);
  protected readonly hoveredNode = computed(() => {
    const id = this.hovered();
    const view = this.nodes.find((n) => n.id === id);
    if (!view || !this.topo().nodes.has(view.id)) return null;
    const top = topOf(view.id);
    return { node: view.node, x: top.x, y: top.y - 46 };
  });

  /** The node of the step shown in the side panel (the latest, or the one picked on the timeline). */
  protected readonly current = computed(() => {
    const played = this.lab.current();
    if (!played) return null;
    return { node: nodeOf(played.step), tone: TONE_OF_STEP[stepTone(played.step)] };
  });

  private readonly activeFaults = computed(() => {
    const link = this.topo().faultLink;
    return link ? this.lab.faults().filter((f) => f.link === 'orchestrator-to-payment' && f.active) : [];
  });

  protected readonly links = computed(() => {
    const t = this.topo();
    const fault = this.activeFaults()[0];
    return t.links.map((l) => ({
      id: l.id,
      kind: l.kind,
      d: pathOf(l.points),
      slow: fault?.kind === 'LATENCY' && l.id === t.faultLink?.id,
      cut: fault?.kind === 'CUT' && l.id === t.faultLink?.id,
    }));
  });

  protected readonly pipes = computed(() =>
    [...this.topo().pipes].map((id) => {
      const top = topOf(id);
      return { id, x: top.x, y: top.y, d: `M${top.x} ${top.y} L${top.x} ${SHELF.y + SHELF.thickness}` };
    }),
  );

  protected readonly faultChip = computed(() => {
    const link = this.topo().faultLink;
    if (!link) return null;
    // Beside the link, below the row of service labels.
    const on = pointAt(link.points, 0.33);
    const mid = { x: on.x + 42, y: on.y + 22 };
    const fault = this.activeFaults()[0];
    if (!fault) return { ...mid, kind: 'idle', icon: 'gauge' as IconName, text: 'toxiproxy' };
    return fault.kind === 'CUT'
      ? { ...mid, kind: 'cut', icon: 'scissors' as IconName, text: `link cut · ${fault.millis / 1000} s` }
      : { ...mid, kind: 'slow', icon: 'gauge' as IconName, text: `+${fault.millis} ms each way` };
  });

  /** Kafka's log as a ring of records; the head is the next free one. */
  private readonly records = signal<(Tone | null)[]>(Array(RECORDS).fill(null));
  private readonly head = signal(0);
  protected readonly recordViews = computed(() => {
    const records = this.records();
    return records.map((tone, i) => ({ ...RECORD_SHAPES[i], tone: tone ?? 'empty', head: i === this.head() }));
  });

  protected readonly badges = signal<Badge[]>([]);

  private tweens: Tween[] = [];
  private frame = 0;
  private readonly timers = new Set<ReturnType<typeof setTimeout>>();
  private last: NodeId = 'booking';
  private afterRain = false;
  private badgeId = 0;
  private readonly gateQueue: number[] = [];
  private retry?: ReturnType<typeof setInterval>;

  constructor() {
    const destroyRef = inject(DestroyRef);
    const stopPlaying = this.lab.onPlayed((played) => this.play(played));
    const stopGate = this.lab.onGate((update) => this.gateQueue.push(update.status));
    const gateTimer = setInterval(() => this.nextGateAnswer(), 90);
    destroyRef.onDestroy(() => {
      stopPlaying();
      stopGate();
      clearInterval(gateTimer);
      this.reset();
    });

    // A new run, a new saga followed or a new pick: start from an empty map.
    effect(() => {
      this.lab.epoch();
      untracked(() => this.reset());
    });
    // Rain starts: the weather station reports it through Kafka.
    effect(() => {
      if (this.raining()) untracked(() => this.event('weather', 'booking', 'async', () => this.pulse('booking', 'sync')));
    });
    // The link is cut: Temporal keeps trying the charge, and every attempt bounces off the cut.
    effect(() => {
      const cut = this.activeFaults().some((f) => f.kind === 'CUT');
      untracked(() => this.retryWhile(cut));
    });
    // A tournament's entry list changed: the entry goes through the gateway, the row lock decides, Redis shows it.
    effect(() => {
      const board = this.lab.board();
      if (board) untracked(() => this.entry(board.change));
    });
  }

  protected px(x: number): number {
    return ((x - VIEW.x) / VIEW.width) * 100;
  }

  protected py(y: number): number {
    return ((y - VIEW.y) / VIEW.height) * 100;
  }

  // ---- Steps ------------------------------------------------------------------------------------

  private play(played: PlayedStep): void {
    const { step, sagaType } = played;
    const lesson = step.sagaType === 'lesson' || sagaType === 'lesson';
    const target = nodeOf(step);
    if (step.step === 'HOLD_SLOT' && !lesson) this.afterRain = false;
    if (step.step === 'RAIN_OUT') this.afterRain = true;
    const mode = this.afterRain
      ? { sync: false, orchestrated: false }
      : lesson
        ? { sync: true, orchestrated: true }
        : saga(sagaType as SagaType);
    const out: Tone = step.compensation ? 'undo' : mode.sync ? 'sync' : 'async';
    const answer: Tone = step.rejected ? 'fail' : out;
    const arrive = () => this.arrive(played, target);

    if (lesson && step.step === 'RESERVE_COACH') {
      this.request('coaching', arrive);
    } else if (lesson && target === 'coaching') {
      this.later(240, arrive);
    } else if (lesson) {
      this.call('coaching', target, out, answer, arrive, true);
    } else if (step.step === 'RAIN_OUT') {
      this.later(200, arrive);   // the rain's event already reached booking-service
    } else if (target === 'booking' && this.afterRain) {
      this.later(240, arrive);   // booking-service's waitlist worker acts by itself
    } else if (step.step === 'HOLD_SLOT') {
      // The client's request reaches booking-service. Epic hands the whole booking to the orchestrator, which holds.
      if (sagaType === 'epic') {
        this.request('booking', () =>
          this.call('booking', 'orchestrator', 'sync', 'sync', () => this.call('orchestrator', 'booking', 'sync', answer, arrive, false), false, 0.6),
        );
      } else {
        this.request('booking', arrive);
      }
    } else if (mode.orchestrated && mode.sync) {
      this.call('orchestrator', target, out, answer, arrive, true);
    } else if (mode.orchestrated) {
      this.event('orchestrator', target, out, arrive);   // a command over Kafka
    } else if (target !== this.last && mode.sync) {
      this.call(this.last, target, out, answer, arrive, false);   // the call chain
    } else if (target !== this.last) {
      this.event(this.last, target, out, arrive);
    } else {
      this.later(200, arrive);   // the same service acts again (the next charge)
    }
    this.last = target;
  }

  private arrive(played: PlayedStep, target: NodeId): void {
    const { step } = played;
    const tone = stepTone(step);
    this.pulse(target, TONE_OF_STEP[tone]);
    this.badge(target, TONE_OF_STEP[tone], TONE_ICON[tone], stepLabel(step));
    if (step.step === 'PAY_OUT') this.coin('payment', step.playerId === 'club' ? 'club' : 'coach', 'ok');
    if (step.step === 'REVERSE_PAYOUT') this.coin('payment', step.playerId === 'club' ? 'club' : 'coach', 'undo', true);
    if (notifies(played)) {
      const from: NodeId = step.sagaType === 'lesson' ? 'coaching' : 'booking';
      this.later(260, () => this.event(from, 'notification', 'async', () => this.pulse('notification', 'async')));
    }
  }

  // ---- Messengers -------------------------------------------------------------------------------

  /** The players' request through the gateway. */
  private request(to: NodeId, done: () => void): void {
    const route = [...link('players', 'gateway').points, ...link('gateway', to).points.slice(1)];
    this.travel(route, 'sync', Math.min(620, 220 + length(route) * 0.9), done);
  }

  /** A REST call; when the caller waits for it (orchestration), the answer travels back. */
  private call(from: NodeId, to: NodeId, out: Tone, answer: Tone, done: () => void, reply: boolean, pace = 1): void {
    const route = link(from, to).points;
    const t = this.topo();
    const slow = this.activeFaults().some((f) => f.kind === 'LATENCY') && t.faultLink?.id === `${from}>${to}`;
    const duration = Math.min(520, 160 + length(route) * 0.85) * pace * (slow ? 1.9 : 1);
    this.travel(route, out, duration, () => {
      done();
      if (reply) this.travel([...route].reverse(), answer, duration * 0.75, () => {}, true);
    });
  }

  /** An event through Kafka: up the producer's pipe, a record in the log, down the consumer's pipe. */
  private event(from: NodeId, to: NodeId, tone: Tone, done: () => void): void {
    const route = rounded(viaKafka(from, to), 10);
    const rise = (topOf(from).y - SHELF.y) / length(route);
    this.travel(route, tone, Math.min(900, 300 + length(route) * 0.55), done, false, [
      { at: rise, fn: () => this.append(tone) },
    ]);
  }

  /** A payout coin between payment-service and a payee chip (back to the bank when reversed). */
  private coin(bank: NodeId, payee: 'club' | 'coach', tone: Tone, back = false): void {
    const a = at(bank);
    const b = PAYEE_AT[payee];
    const route = rounded([a, { x: a.x + (b.x - a.x) * 0.5, y: a.y + 70 }, b], 24);
    this.travel(back ? [...route].reverse() : route, tone, 620, () => {});
  }

  private travel(route: Point[], tone: Tone, duration: number, done: () => void, hollow = false, marks: Tween['marks'] = []): void {
    const layer = this.packetLayer()?.nativeElement;
    if (!layer || typeof requestAnimationFrame === 'undefined') {
      done();
      return;
    }
    const ns = 'http://www.w3.org/2000/svg';
    const el = document.createElementNS(ns, 'g');
    el.setAttribute('class', `packet${hollow ? ' hollow' : ''}`);
    el.setAttribute('data-tone', tone);
    const glow = document.createElementNS(ns, 'circle');
    glow.setAttribute('r', '11');
    glow.setAttribute('class', 'glow');
    const dot = document.createElementNS(ns, 'circle');
    dot.setAttribute('r', hollow ? '4.6' : '5.6');
    dot.setAttribute('class', 'dot');
    el.append(glow, dot);
    const p = route[0];
    el.setAttribute('transform', `translate(${p.x} ${p.y})`);
    layer.appendChild(el);
    this.tweens.push({ el, route, start: performance.now(), duration, marks, done });
    this.frame ||= requestAnimationFrame(this.tick);
  }

  private readonly tick = (now: number): void => {
    for (const t of [...this.tweens]) {
      const k = Math.min(1, (now - t.start) / t.duration);
      const e = k < 0.5 ? 4 * k ** 3 : 1 - (-2 * k + 2) ** 3 / 2;
      const p = pointAt(t.route, e);
      t.el.setAttribute('transform', `translate(${p.x.toFixed(1)} ${p.y.toFixed(1)})`);
      for (const m of t.marks) {
        if (!m.done && e >= m.at) {
          m.done = true;
          m.fn();
        }
      }
      if (k >= 1) {
        t.el.remove();
        this.tweens.splice(this.tweens.indexOf(t), 1);
        t.done();
      }
    }
    this.frame = this.tweens.length ? requestAnimationFrame(this.tick) : 0;
  };

  // ---- Effects ----------------------------------------------------------------------------------

  private pulse(id: NodeId, tone: Tone): void {
    const root = this.host.nativeElement;
    const ring = root.querySelector<SVGPathElement>(`[data-pulse="${id}"]`);
    ring?.setAttribute('data-tone', tone);
    ring?.animate?.(
      [
        { opacity: 0.95, transform: 'scale(.86)' },
        { opacity: 0, transform: 'scale(1.32)' },
      ],
      { duration: 900, easing: 'cubic-bezier(.2,.7,.3,1)' },
    );
    root.querySelector<SVGGElement>(`[data-body="${id}"]`)?.animate?.(
      [{ transform: 'translateY(0)' }, { transform: 'translateY(-7px)' }, { transform: 'translateY(0)' }],
      { duration: 420, easing: 'cubic-bezier(.3,.7,.4,1)' },
    );
  }

  private badge(id: NodeId, tone: Tone, icon: IconName, text: string): void {
    const top = topOf(id);
    const badge = { id: ++this.badgeId, x: top.x, y: top.y - 26, tone, icon, text };
    this.badges.update((all) => [...all.slice(-5), badge]);
    this.later(1700, () => this.badges.update((all) => all.filter((b) => b.id !== badge.id)));
  }

  private append(tone: Tone): void {
    const head = this.head();
    this.records.update((all) => all.map((r, i) => (i === head ? tone : i === (head + 1) % RECORDS ? null : r)));
    this.head.set((head + 1) % RECORDS);
  }

  /** One answer of the gateway in a rush: a request comes in, the gate lets it pass or turns it back. */
  private nextGateAnswer(): void {
    const status = this.gateQueue.shift();
    if (status === undefined) return;
    const passed = status === 201 || status === 202 || status === 504;
    const tone: Tone = passed ? 'ok' : status === 409 ? 'neutral' : 'fail';
    const route = link('players', 'gateway').points;
    this.travel(route, tone, 260, () => {
      this.pulse('gateway', tone);
      if (!passed) this.travel([...route].reverse(), tone, 220, () => {}, true);
    });
  }

  /** A tournament entry: through the gateway, decided under the row lock, the board rewritten in Redis. */
  private entry(change: string): void {
    if (change === 'OPEN') {
      this.pulse('tournament', 'ok');
      return;
    }
    this.request('tournament', () => {
      this.pulse('tournament', change === 'WITHDRAWN' ? 'undo' : 'ok');
      this.travel(link('tournament', 'postgres').points, 'sync', 200, () => this.pulse('postgres', 'neutral'));
      this.travel(link('tournament', 'redis').points, 'async', 300, () => this.pulse('redis', 'async'));
      this.travel(rounded(intoKafka('tournament'), 8), 'async', 260, () => this.append('async'));
    });
  }

  /** While the link is cut, an attempt runs into the cut about once a second and bounces back. */
  private retryWhile(cut: boolean): void {
    clearInterval(this.retry);
    this.retry = undefined;
    const faulty = this.topo().faultLink;
    if (!cut || !faulty) return;
    const half = Array.from({ length: 12 }, (_, i) => pointAt(faulty.points, (i / 11) * 0.5));
    const attempt = () =>
      this.travel(half, 'sync', 320, () => {
        this.travel([...half].reverse(), 'fail', 260, () => {}, true);
      });
    attempt();
    this.retry = setInterval(attempt, 950);
  }

  private later(ms: number, fn: () => void): void {
    const timer = setTimeout(() => {
      this.timers.delete(timer);
      fn();
    }, ms);
    this.timers.add(timer);
  }

  private reset(): void {
    this.timers.forEach(clearTimeout);
    this.timers.clear();
    for (const t of this.tweens) t.el.remove();
    this.tweens = [];
    if (this.frame) cancelAnimationFrame(this.frame);
    this.frame = 0;
    clearInterval(this.retry);
    this.retry = undefined;
    this.gateQueue.length = 0;
    this.badges.set([]);
    this.records.set(Array(RECORDS).fill(null));
    this.head.set(0);
    this.last = 'booking';
    this.afterRain = false;
  }
}

// ---- Static geometry ------------------------------------------------------------------------------

function nodeView(node: StageNode): NodeView {
  const p = at(node.id);
  const solid = prism(p, node.plan, node.height);
  const reach = Math.max(...node.plan.map(([u, v]) => (u + v) * SIN30 * UNIT));
  const radius = Math.max(...node.plan.map(([u, v]) => Math.hypot(u, v)));
  const grow = (plan: Plan, f: number): Plan => plan.map(([u, v]) => [u * f, v * f]);
  const top = solid.topCenter;
  const s = (UNIT * 0.92) / 24;
  return {
    id: node.id,
    node,
    sides: solid.sides.map((f) => ({ points: f.points, fill: mix(node.theme.side, node.theme.dark, f.shade) })),
    top: solid.top,
    outline: solid.outline,
    edges: solid.edges,
    ring: flat(p, grow(node.plan, 1 + 0.55 / radius)),
    shadow: flat({ x: p.x + 7, y: p.y + 5 }, grow(node.plan, 1.06)),
    glyph: ICONS[node.icon],
    glyphTransform: `translate(${top.x.toFixed(1)} ${top.y.toFixed(1)}) scale(${(Math.SQRT2 * COS30 * s).toFixed(3)} ${(Math.SQRT2 * SIN30 * s).toFixed(3)}) translate(-12 -12)`,
    chip: { x: p.x, y: p.y + reach + 13 },
  };
}

/** The record cells on the Kafka shelf: small cubes in a row. */
const RECORD_SHAPES = Array.from({ length: RECORDS }, (_, i) => {
  const gap = (SHELF.x2 - SHELF.x1 - 44) / (RECORDS - 1);
  const p = { x: SHELF.x1 + 22 + i * gap, y: SHELF.y - SHELF.depth / 2 + 6.5 };
  const solid = prism(p, [[-0.3, -0.3], [0.3, -0.3], [0.3, 0.3], [-0.3, 0.3]], 0.42);
  const lit = solid.sides.find((f) => f.shade < 0.5);
  const shaded = solid.sides.find((f) => f.shade >= 0.5);
  return { top: solid.top, left: lit?.points ?? '', right: shaded?.points ?? '', outline: solid.outline };
});

function mix(a: string, b: string, t: number): string {
  const pa = parseInt(a.slice(1), 16);
  const pb = parseInt(b.slice(1), 16);
  const channel = (shift: number) => Math.round(((pa >> shift) & 255) * (1 - t) + ((pb >> shift) & 255) * t);
  return `#${((channel(16) << 16) | (channel(8) << 8) | channel(0)).toString(16).padStart(6, '0')}`;
}

