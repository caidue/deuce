import * as Phaser from 'phaser';
import type { PlayedStep } from '../lab/saga-lab';
import { saga, type BoardUpdate, type FaultUpdate, type GateTally, type GateUpdate, type SagaType } from '../lab/lab-types';
import { PALETTE } from '../theme/palette';
import { BUILDINGS, DOORS, PATH_ROW, Place, TILE, groundLayer, objectLayer } from './club-map';

const ASSETS = 'assets/pixel/placeholder';
/** Character frames in Kenney Tiny Dungeon used as placeholder tennis players and the umpire. */
const PLAYER_FRAMES = [85, 88, 98, 99];
const UMPIRE_FRAME = 100;
const GATEKEEPER_FRAME = 97;
const COACH_FRAME = 87;

const PATH_Y = PATH_ROW * TILE + TILE / 2;
const DOOR_Y = PATH_Y - TILE;
const doorX = (place: Place) => DOORS[place] * TILE + TILE / 2;
/** The club's entrance (the gateway, ADR 0014): players come in from the left through it. */
const GATE_X = 18;

/** Court rectangles in world pixels. Court 1 is the one the lab books. */
const COURTS = [
  { x: 172, y: 124, w: 64, h: 44, surface: PALETTE.clay },
  { x: 246, y: 124, w: 64, h: 44, surface: PALETTE.hard },
];
const COURT = COURTS[0];
const UMPIRE = { x: COURT.x + COURT.w / 2, y: COURT.y - 14 };
/** In a lesson the coach waits beside court 1 (ADR 0018). */
const COACH = { x: COURT.x + COURT.w + 4, y: COURT.y + COURT.h - 6 };

/**
 * coaching-service orchestrates the lesson and reports every step itself, so the world shows each step where it
 * happens: the coach's hour and the court at the clubhouse, the charge and the payouts at the bank.
 */
const LESSON_PLACE: Record<string, Place> = {
  RESERVE_COACH: 'booking',
  HOLD_SLOT: 'booking',
  CONFIRM_BOOKING: 'booking',
  CANCEL_BOOKING: 'booking',
  RELEASE_COACH: 'booking',
  SETTLE_LESSON: 'booking',
  CHARGE_LESSON: 'payment',
  PAY_OUT: 'payment',
  // The cancellation (ADR 0021)
  CANCEL_LESSON: 'booking',
  REFUND_LESSON: 'payment',
  REVERSE_PAYOUT: 'payment',
  CLOSE_LESSON: 'booking',
};

const SERVICE_PLACE: Record<string, Place> = {
  'booking-service': 'booking',
  'player-service': 'player',
  'payment-service': 'payment',
};

/**
 * The club, driven by real saga steps (docs/VISUAL_DESIGN.md §3). Each played step becomes one animation:
 *
 * - Epic (orchestrated): the umpire sends a blue runner to the service that performs the step and waits.
 * - Anthology (choreographed): the umpire's chair stays empty; a yellow envelope goes from the service that acted
 *   last through the Kafka post office to the service that reacts.
 * - Compensations travel in purple, rejections end in a red cross, successes in a green tick.
 * - Rain (ADR 0013): booking-service rains out, moves or cancels the booking by itself, and the refunds and quota
 *   release follow its event through Kafka, whatever the saga type: after RAIN_OUT every step is choreographed.
 * - A lesson (ADR 0018): one player and the coach. The umpire stands for coaching-service's Temporal workflow and sends
 *   runners; after the charge (the pivot) coins go from the bank to the club and to the coach. An unreachable coach
 *   (ADR 0019) gets a red "!" and their coin waits.
 */
export class ClubScene extends Phaser.Scene {
  private scoreboard?: Phaser.GameObjects.Text;
  private umpire?: Phaser.GameObjects.Sprite;
  private coach?: Phaser.GameObjects.Sprite;
  private cupBoard?: Phaser.GameObjects.Text;
  private players: Phaser.GameObjects.Sprite[] = [];
  private lastPlace: Place = 'booking';
  private faultLayer?: Phaser.GameObjects.Container;
  private gateTally?: Phaser.GameObjects.Text;
  /** Answers of the gate waiting to be shown; a rush answers dozens at once, the scene lets them out one by one. */
  private readonly gateAnswers: number[] = [];
  private readonly gateBubbles = new Set<Phaser.GameObjects.Text>();
  /** Set by RAIN_OUT: from then on booking-service and its events drive the steps, not the saga. */
  private afterRain = false;

  /** @param onReady called once the scene is built; scene.events only exists after Phaser booted the scene */
  constructor(private readonly onReady: (scene: ClubScene) => void = () => {}) {
    super('club');
  }

  preload(): void {
    this.load.image('town', `${ASSETS}/kenney-tiny-town/tilemap_packed.png`);
    this.load.spritesheet('chars', `${ASSETS}/kenney-tiny-dungeon/tilemap_packed.png`, {
      frameWidth: TILE,
      frameHeight: TILE,
    });
  }

  create(): void {
    this.drawTiles(groundLayer());
    this.drawTiles(objectLayer());
    this.drawLabels();
    COURTS.forEach((c) => this.drawCourt(c));
    this.drawScoreboard();
    this.drawUmpire();
    this.drawGate();
    this.time.addEvent({ delay: 100, loop: true, callback: () => this.nextGateAnswer() });
    this.players = PLAYER_FRAMES.map((frame) => this.add.sprite(-TILE, PATH_Y, 'chars', frame));
    this.coach = this.add.sprite(COACH.x, COACH.y, 'chars', COACH_FRAME).setVisible(false);
    this.onReady(this);
  }

  /** Animates one saga step. Called once per beat by the world component. */
  play({ step, sagaType }: PlayedStep): void {
    const lesson = step.sagaType === 'lesson' || sagaType === 'lesson';
    const place = (lesson ? LESSON_PLACE[step.step] : SERVICE_PLACE[step.service]) ?? 'booking';
    if (lesson && step.step === 'RESERVE_COACH') this.startLesson();
    if (step.step === 'HOLD_SLOT') this.afterRain = false;
    if (step.step === 'RAIN_OUT') this.afterRain = true;
    const { sync, orchestrated } = this.afterRain
      ? { sync: false, orchestrated: false }
      : lesson
        ? { sync: true, orchestrated: true }   // a Temporal workflow calling REST, like Epic
        : saga(sagaType as SagaType);
    const colour = step.compensation ? PALETTE.undo : sync ? PALETTE.sync : PALETTE.async;
    this.umpire?.setAlpha(orchestrated ? 1 : 0.25);

    if (step.step === 'HOLD_SLOT') {
      this.lastPlace = 'booking';
      this.walkPlayersTo(doorX('booking'), DOOR_Y);
      this.scoreboard?.setText('C1 held').setColor(hex(PALETTE.async));
    }

    const arrive = () => {
      this.mark(place, step.rejected ? PALETTE.fail : step.compensation ? PALETTE.undo : PALETTE.ok, step.rejected);
      if (step.step === 'CHARGE_SHARE' && !step.rejected) this.coin(place, PALETTE.async, -1);
      if (step.step === 'REFUND_SHARE') this.coin(place, PALETTE.undo, 1);
      if (step.step === 'CONFIRM_BOOKING' && !step.rejected) this.confirmCourt();
      if (step.step === 'FAIL_BOOKING') this.releaseCourt();
      if (step.step === 'RAIN_OUT') this.waitForIndoorCourt();
      if (step.step === 'MOVE_INDOORS') this.moveIndoors();
      if (step.step === 'CANCEL_BOOKING') this.releaseCourt();
      if (step.step === 'CHARGE_LESSON' && !step.rejected) this.pivot();
      if (step.step === 'PAY_OUT') this.payOut(step.playerId === 'club');
      if (step.step === 'RELEASE_COACH') this.coach?.setAlpha(0.3);
      if (step.step === 'SETTLE_LESSON') this.scoreboard?.setText('C1 lesson').setColor(hex(PALETTE.ok));
      if (step.step === 'CANCEL_LESSON') this.pivot('CANCEL');
      if (step.step === 'REFUND_LESSON') this.coin('payment', PALETTE.undo, 1);
      if (step.step === 'REVERSE_PAYOUT') this.payBack(step.playerId === 'club');
      if (step.step === 'CLOSE_LESSON') this.coach?.setAlpha(0.3);
    };

    if (lesson && step.step === 'RESERVE_COACH') {
      this.time.delayedCall(300, arrive);   // the coach's hour is coaching-service's own
    } else if (place === 'booking' && this.afterRain) {
      this.time.delayedCall(300, arrive);   // booking-service's waitlist worker acts by itself
    } else if (step.step === 'HOLD_SLOT' && !this.firstStepFromUmpire(sagaType)) {
      this.time.delayedCall(500, arrive);   // the client's request reaches the club
    } else if (orchestrated && sync) {
      this.runner(UMPIRE.x, UMPIRE.y, place, colour, arrive);
    } else if (orchestrated) {
      this.envelope('kafka', place, colour, arrive, UMPIRE);   // commands from the umpire via the post office
    } else if (place !== this.lastPlace && sync) {
      this.runner(doorX(this.lastPlace), DOOR_Y, place, colour, arrive);   // call chain: the last service calls the next
    } else if (place !== this.lastPlace) {
      this.envelope(this.lastPlace, place, colour, arrive);
    } else {
      this.time.delayedCall(200, arrive);   // the same service acts again on its own (e.g. the next charge)
    }
    this.lastPlace = place;
  }

  /**
   * Draws the active network faults on the road from the umpire to the bank (Toxiproxy link
   * orchestrator-to-payment): mud for latency, a fence for a cut link (docs/VISUAL_DESIGN.md §3).
   */
  showFaults(faults: FaultUpdate[]): void {
    if (this.faultLayer) this.tweens.killTweensOf(this.faultLayer.list);
    this.faultLayer?.destroy();
    this.faultLayer = this.add.container(0, 0).setDepth(1);
    if (faults.some((f) => f.kind === 'RAIN')) this.drawRain(this.faultLayer);
    const unreachable = faults.some((f) => f.kind === 'UNREACHABLE');
    this.coach?.setTint(unreachable ? 0x777777 : 0xffffff);
    if (unreachable) {
      this.faultLayer.add(this.label(COACH.x - 2, COACH.y - 24, '!', PALETTE.fail));
      this.faultLayer.add(this.label(COACH.x - 18, COACH.y + 6, 'no signal', PALETTE.fail));
    }
    for (const fault of faults.filter((f) => f.link === 'orchestrator-to-payment')) {
      const from = doorX('kafka') + 12;
      const to = doorX('payment') - 10;
      if (fault.kind === 'LATENCY') {
        for (let x = from; x < to; x += 9) {
          this.faultLayer.add(this.add.ellipse(x, PATH_Y + ((x / 9) % 2) * 2 - 1, 8, 4, 0x6b4a2b));
        }
      } else {
        const x = (from + to) / 2;
        for (let dy = -6; dy <= 6; dy += 4) this.faultLayer.add(this.add.rectangle(x, PATH_Y + dy, 10, 1, 0x6b4a2b));
        this.faultLayer.add(this.add.rectangle(x - 4, PATH_Y, 2, 14, 0x6b4a2b));
        this.faultLayer.add(this.add.rectangle(x + 4, PATH_Y, 2, 14, 0x6b4a2b));
        this.faultLayer.add(this.label(x - 3, PATH_Y - 22, '!', PALETTE.fail));
      }
    }
  }

  /**
   * Rain over the club: a grey veil, puddles on the outdoor courts and drops that fall on a loop. Pixel shapes only,
   * no image assets.
   */
  private drawRain(layer: Phaser.GameObjects.Container): void {
    layer.add(this.add.rectangle(0, 0, this.scale.width, this.scale.height, 0x46506a, 0.25).setOrigin(0));
    for (const c of COURTS) {
      [[0.3, 0.35], [0.7, 0.6], [0.45, 0.8]].forEach(([fx, fy]) =>
        layer.add(this.add.ellipse(c.x + c.w * fx, c.y + c.h * fy, 12, 4, 0x9fc6e8, 0.8)),
      );
    }
    for (let i = 0; i < 48; i++) {
      const x = (i * 37) % this.scale.width;
      const y = (i * 53) % this.scale.height;
      const drop = this.add.rectangle(x, y, 1, 4, 0xc8dcf0, 0.9);
      layer.add(drop);
      this.tweens.add({
        targets: drop,
        y: { from: -6, to: this.scale.height + 6 },
        x: x - 6,
        duration: 700,
        delay: (i * 97) % 700,
        repeat: -1,
      });
    }
  }

  /** Epic's hold is the orchestrator's first call; in every other variant booking-service holds by itself. */
  private firstStepFromUmpire(sagaType: PlayedStep['sagaType']): boolean {
    return sagaType === 'epic' || sagaType === 'lesson';
  }

  /** One answer of the gateway in a rush: queued, then shown as a bubble at the gate. */
  gate(update: GateUpdate): void {
    this.gateAnswers.push(update.status);
  }

  /** The rush's running count above the gate, or nothing outside a rush. */
  showGateTally(tally: GateTally | null): void {
    this.gateTally?.setText(tally ? `✓${tally.passed} ✗${tally.taken} !${tally.turnedBack}` : '');
  }

  private nextGateAnswer(): void {
    const status = this.gateAnswers.shift();
    if (status === undefined) return;
    const passed = status === 201 || status === 202 || status === 504;
    const [symbol, colour] = passed ? ['✓', PALETTE.ok] : status === 409 ? ['✗', PALETTE.paper] : ['!', PALETTE.fail];
    const bubble = this.label(GATE_X - 3 + Phaser.Math.Between(-10, 10), PATH_Y - 26, symbol, colour);
    this.gateBubbles.add(bubble);
    this.tweens.add({
      targets: bubble,
      y: bubble.y - 12,
      alpha: 0,
      duration: 500,
      onComplete: () => {
        this.gateBubbles.delete(bubble);
        bubble.destroy();
      },
    });
  }

  /** A tournament run (ADR 0019): the cup's entry list lives in Redis too, so the Redis board shows it. */
  showBoard(board: BoardUpdate | null): void {
    this.cupBoard
      ?.setText(board ? `Cup ${board.draw.length}+${board.waitlist.length}` : 'C2 free')
      .setColor(hex(board ? PALETTE.async : PALETTE.grass));
  }

  /** Back to the empty club, e.g. before a replay. */
  reset(): void {
    this.tweens.killAll();
    this.gateBubbles.forEach((bubble) => bubble.destroy());   // their fade was just killed
    this.gateBubbles.clear();
    this.players.forEach((p) => p.setPosition(-TILE, PATH_Y).setAlpha(1).setVisible(true));
    this.coach?.setVisible(false).setAlpha(1);
    this.scoreboard?.setText('C1 free').setColor(hex(PALETTE.grass));
    this.lastPlace = 'booking';
    this.afterRain = false;
  }

  // ---- Messengers -------------------------------------------------------------------------------

  /** Sync call: a runner goes to the door and back; the caller waits (shown by the "…" above the umpire). */
  private runner(fromX: number, fromY: number, to: Place, colour: number, arrive: () => void): void {
    const runner = this.add.container(fromX, fromY, [
      this.add.rectangle(0, 0, 6, 8, PALETTE.ink),
      this.add.rectangle(0, 0, 4, 6, colour),
    ]);
    const waiting = this.label(UMPIRE.x - 4, UMPIRE.y - 20, '…');
    this.tweens.chain({
      targets: runner,
      tweens: [
        { x: doorX(to), y: PATH_Y, duration: 380 },
        { y: DOOR_Y, duration: 80, onComplete: arrive },
        { x: fromX, y: fromY, duration: 380, delay: 120 },
      ],
      onComplete: () => {
        runner.destroy();
        waiting.destroy();
      },
    });
  }

  /** Async message: an envelope via the Kafka post office; the sender does not wait. */
  private envelope(from: Place, to: Place, colour: number, arrive: () => void, start?: { x: number; y: number }): void {
    const envelope = this.add.container(start?.x ?? doorX(from), start?.y ?? DOOR_Y, [
      this.add.rectangle(0, 0, 8, 6, PALETTE.ink),
      this.add.rectangle(0, 0, 6, 4, colour),
    ]);
    this.tweens.chain({
      targets: envelope,
      tweens: [
        { y: PATH_Y, duration: 80 },
        { x: doorX('kafka'), duration: 320 },
        { y: DOOR_Y, duration: 80, yoyo: true, hold: 120 },
        { x: doorX(to), duration: 320 },
        { y: DOOR_Y, duration: 80, onComplete: arrive },
      ],
      onComplete: () => envelope.destroy(),
    });
  }

  // ---- Effects ----------------------------------------------------------------------------------

  private mark(place: Place, colour: number, cross: boolean): void {
    const mark = this.label(doorX(place) - 3, DOOR_Y - 26, cross ? '✗' : '✓', colour);
    this.tweens.add({ targets: mark, y: mark.y - 6, alpha: 0, delay: 500, duration: 400, onComplete: () => mark.destroy() });
  }

  /** A coin flies into the building (direction -1) or out of it (+1). */
  private coin(place: Place, colour: number, direction: number): void {
    const coin = this.add.circle(doorX(place) + 10, DOOR_Y - direction * 10, 3, colour).setStrokeStyle(1, PALETTE.ink);
    this.tweens.add({ targets: coin, y: DOOR_Y + direction * 10, alpha: 0, duration: 500, onComplete: () => coin.destroy() });
  }

  /** A lesson has one player, and the coach waits at the court. */
  private startLesson(): void {
    this.players.forEach((p, i) => p.setVisible(i === 0));
    this.coach?.setVisible(true).setAlpha(1);
    this.scoreboard?.setText('C1 coach').setColor(hex(PALETTE.async));
  }

  /** The charge went through: past this point the lesson only goes forward. */
  private pivot(text = 'PIVOT'): void {
    const sign = this.label(doorX('payment') - 14, DOOR_Y - 40, text, PALETTE.ok);
    this.tweens.add({ targets: sign, y: sign.y - 8, alpha: 0, delay: 700, duration: 500, onComplete: () => sign.destroy() });
  }

  /** A payout: a coin goes from the bank to the clubhouse (the court fee) or to the coach. */
  private payOut(toClub: boolean): void {
    const coin = this.add.circle(doorX('payment'), DOOR_Y, 3, PALETTE.ok).setStrokeStyle(1, PALETTE.ink).setDepth(2);
    const to = toClub ? { x: doorX('booking'), y: DOOR_Y } : COACH;
    this.tweens.chain({
      targets: coin,
      tweens: [
        { y: PATH_Y, duration: 120 },
        { x: to.x, duration: 700 },
        { y: to.y, duration: 200 },
      ],
      onComplete: () => coin.destroy(),
    });
  }

  /** A cancelled lesson's payout goes back: a purple coin from the clubhouse or the coach to the bank. */
  private payBack(fromClub: boolean): void {
    const from = fromClub ? { x: doorX('booking'), y: DOOR_Y } : COACH;
    const coin = this.add.circle(from.x, from.y, 3, PALETTE.undo).setStrokeStyle(1, PALETTE.ink).setDepth(2);
    this.tweens.chain({
      targets: coin,
      tweens: [
        { y: PATH_Y, duration: 200 },
        { x: doorX('payment'), duration: 700 },
        { y: DOOR_Y, duration: 120 },
      ],
      onComplete: () => coin.destroy(),
    });
  }

  private confirmCourt(): void {
    this.scoreboard?.setText('C1 booked').setColor(hex(PALETTE.ok));
    const spots = [
      [COURT.x + 12, COURT.y + 12],
      [COURT.x + 12, COURT.y + COURT.h - 12],
      [COURT.x + COURT.w - 12, COURT.y + 12],
      [COURT.x + COURT.w - 12, COURT.y + COURT.h - 12],
    ];
    this.players.forEach((player, i) =>
      this.tweens.chain({
        targets: player,
        tweens: [
          { x: spots[i][0], y: PATH_Y, duration: 500, delay: i * 80 },
          { y: spots[i][1], duration: 300 },
        ],
      }),
    );
  }

  /** Rained out: the players leave the wet court and wait at the clubhouse for the indoor court. */
  private waitForIndoorCourt(): void {
    this.scoreboard?.setText('C1 rain').setColor(hex(PALETTE.fail));
    this.walkPlayersFromCourtTo(doorX('booking'), DOOR_Y + 6);
  }

  /** Moved to the indoor court, which is inside the clubhouse. */
  private moveIndoors(): void {
    this.scoreboard?.setText('C1 indoor').setColor(hex(PALETTE.ok));
    this.players.forEach((player, i) =>
      this.tweens.add({ targets: player, y: DOOR_Y - 4, alpha: 0, duration: 400, delay: i * 80 }),
    );
  }

  private walkPlayersFromCourtTo(x: number, y: number): void {
    this.players.forEach((player, i) =>
      this.tweens.chain({
        targets: player,
        tweens: [
          { y: PATH_Y, duration: 250, delay: i * 80 },
          { x: x - 12 + i * 8, duration: 600 },
          { y, duration: 150 },
        ],
      }),
    );
  }

  private releaseCourt(): void {
    this.scoreboard?.setText('C1 free').setColor(hex(PALETTE.grass));
    this.players.forEach((player, i) =>
      this.tweens.chain({
        targets: player,
        tweens: [
          { y: PATH_Y, duration: 200, delay: i * 80 },
          { x: -TILE, duration: 700 },
        ],
      }),
    );
  }

  private walkPlayersTo(x: number, y: number): void {
    this.players.forEach((player, i) => {
      player.setPosition(-TILE - i * 10, PATH_Y).setAlpha(1);
      this.tweens.chain({
        targets: player,
        tweens: [
          { x: x - 12 + i * 8, duration: 500, delay: i * 60 },
          { y: y + 6, duration: 150 },
        ],
      });
    });
  }

  // ---- Static parts -----------------------------------------------------------------------------

  private drawTiles(data: number[][]): void {
    const map = this.make.tilemap({ data, tileWidth: TILE, tileHeight: TILE });
    const tiles = map.addTilesetImage('town', 'town', TILE, TILE, 0, 0);
    if (tiles) map.createLayer(0, tiles, 0, 0);
  }

  private label(x: number, y: number, value: string, color: number = PALETTE.ink): Phaser.GameObjects.Text {
    return this.add
      .text(x, y, value, { fontFamily: 'Kenney Pixel', fontSize: '16px', color: hex(color) })
      .setDepth(2);
  }

  private drawLabels(): void {
    for (const b of BUILDINGS) {
      const label = this.label(0, 0, b.label);
      const x = b.col * TILE + (3 * TILE - label.width) / 2;
      this.add.rectangle(x - 2, 17, label.width + 4, 12, PALETTE.paper).setOrigin(0);
      label.setPosition(x, 16);
    }
  }

  private drawCourt(c: { x: number; y: number; w: number; h: number; surface: number }): void {
    const g = this.add.graphics();
    g.fillStyle(c.surface).fillRect(c.x, c.y, c.w, c.h);
    g.lineStyle(1, PALETTE.line);
    g.strokeRect(c.x + 3.5, c.y + 3.5, c.w - 7, c.h - 7);
    g.lineBetween(c.x + 16.5, c.y + 4, c.x + 16.5, c.y + c.h - 4);
    g.lineBetween(c.x + c.w - 16.5, c.y + 4, c.x + c.w - 16.5, c.y + c.h - 4);
    g.lineBetween(c.x + 17, c.y + c.h / 2 + 0.5, c.x + c.w - 17, c.y + c.h / 2 + 0.5);
    g.fillStyle(PALETTE.ink).fillRect(c.x + c.w / 2 - 1, c.y + 1, 2, c.h - 2);
  }

  private drawScoreboard(): void {
    const x = 116;
    const y = 124;
    this.add.rectangle(x, y, 50, 44, PALETTE.ink).setOrigin(0);
    this.add.rectangle(x + 2, y + 2, 46, 40, 0x1f3a2a).setOrigin(0);
    this.scoreboard = this.label(x + 5, y + 2, 'C1 free', PALETTE.grass);
    this.cupBoard = this.label(x + 5, y + 14, 'C2 free', PALETTE.grass);
    const title = this.label(x, y - 12, 'Redis');
    this.add.rectangle(x - 2, y - 11, title.width + 4, 12, PALETTE.paper).setOrigin(0).setDepth(1);
  }

  /** Two posts across the path and the gatekeeper beside them. */
  private drawGate(): void {
    const wood = 0x6b4a2b;
    this.add.rectangle(GATE_X - 1, PATH_Y - TILE / 2 - 4, 3, 8, wood).setOrigin(0);
    this.add.rectangle(GATE_X - 1, PATH_Y + TILE / 2 - 4, 3, 8, wood).setOrigin(0);
    this.add.sprite(GATE_X + 10, PATH_Y - TILE + 2, 'chars', GATEKEEPER_FRAME);
    this.gateTally = this.label(1, PATH_Y + 10, '');
  }

  private drawUmpire(): void {
    this.add.rectangle(UMPIRE.x - 6, COURT.y - 6, 12, 4, 0x6b4a2b).setOrigin(0);
    this.umpire = this.add.sprite(UMPIRE.x, UMPIRE.y, 'chars', UMPIRE_FRAME).setAlpha(0.25);
  }
}

function hex(colour: number): string {
  return `#${colour.toString(16).padStart(6, '0')}`;
}
