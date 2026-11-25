import * as Phaser from 'phaser';
import { PALETTE } from '../theme/palette';
import { BUILDINGS, DOORS, PATH_ROW, TILE, groundLayer, objectLayer } from './club-map';

const ASSETS = 'assets/pixel/placeholder';
/** Character frames in Kenney Tiny Dungeon used as placeholder tennis players and the umpire. */
const PLAYER_FRAMES = [85, 88, 98, 99];
const UMPIRE_FRAME = 100;

const PATH_Y = PATH_ROW * TILE + TILE / 2;
const doorX = (col: number) => col * TILE + TILE / 2;

/** Court rectangles in world pixels. */
const COURTS = [
  { x: 172, y: 124, w: 64, h: 44, surface: PALETTE.clay },
  { x: 246, y: 124, w: 64, h: 44, surface: PALETTE.hard },
];

/**
 * Phase 0 placeholder scene: the club with three service buildings, two courts, the Redis
 * scoreboard, a Kafka envelope travelling between buildings and four players walking to court 1.
 * Nothing here is driven by backend events yet (that starts in phase 1).
 */
export class ClubScene extends Phaser.Scene {
  private holdSeconds = 59;
  private scoreboard?: Phaser.GameObjects.Text;

  constructor() {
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
    this.walkPlayers();
    this.sendEnvelope();
  }

  private drawTiles(data: number[][]): void {
    const map = this.make.tilemap({ data, tileWidth: TILE, tileHeight: TILE });
    const tiles = map.addTilesetImage('town', 'town', TILE, TILE, 0, 0);
    if (tiles) map.createLayer(0, tiles, 0, 0);
  }

  private text(x: number, y: number, value: string, color: number = PALETTE.ink): Phaser.GameObjects.Text {
    return this.add.text(x, y, value, {
      fontFamily: 'Kenney Pixel',
      fontSize: '16px',
      color: `#${color.toString(16).padStart(6, '0')}`,
    });
  }

  private drawLabels(): void {
    for (const b of BUILDINGS) {
      const label = this.text(0, 0, b.label);
      const x = b.col * TILE + (3 * TILE - label.width) / 2;
      this.add.rectangle(x - 2, 17, label.width + 4, 12, PALETTE.paper).setOrigin(0);
      label.setPosition(x, 16).setDepth(1);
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
    this.scoreboard = this.text(x + 5, y + 2, '', PALETTE.async);
    this.text(x + 5, y + 14, 'C2 free', PALETTE.grass);
    this.text(x + 5, y + 26, 'C3 free', PALETTE.grass);
    const label = this.text(x, y - 12, 'Redis');
    this.add.rectangle(x - 2, y - 11, label.width + 4, 12, PALETTE.paper).setOrigin(0);
    label.setDepth(1);
    this.updateScoreboard();
    this.time.addEvent({ delay: 1000, loop: true, callback: () => this.updateScoreboard() });
  }

  private updateScoreboard(): void {
    this.holdSeconds = this.holdSeconds <= 0 ? 59 : this.holdSeconds - 1;
    this.scoreboard?.setText(`C1 0:${String(this.holdSeconds).padStart(2, '0')}`);
  }

  private drawUmpire(): void {
    const net = COURTS[0].x + COURTS[0].w / 2;
    this.add.rectangle(net - 6, COURTS[0].y - 6, 12, 4, 0x6b4a2b).setOrigin(0);
    this.add.sprite(net, COURTS[0].y - 14, 'chars', UMPIRE_FRAME);
  }

  private walkPlayers(): void {
    const court = COURTS[0];
    const spots = [
      [court.x + 12, court.y + 12],
      [court.x + 12, court.y + court.h - 12],
      [court.x + court.w - 12, court.y + 12],
      [court.x + court.w - 12, court.y + court.h - 12],
    ];
    PLAYER_FRAMES.forEach((frame, i) => {
      const player = this.add.sprite(-TILE, PATH_Y, 'chars', frame);
      const [sx, sy] = spots[i];
      this.tweens.chain({
        targets: player,
        delay: i * 600,
        loop: -1,
        loopDelay: 1500,
        tweens: [
          { x: doorX(DOORS.booking), duration: 1400 },
          { y: PATH_Y - TILE, duration: 300, yoyo: true, hold: 800 },
          { x: sx, duration: 2200 },
          { y: sy, duration: 700 },
          { alpha: 0.999, duration: 3000 },
          { alpha: 0, duration: 300 },
          { x: -TILE, y: PATH_Y, alpha: 1, duration: 0 },
        ],
      });
    });
  }

  private sendEnvelope(): void {
    const envelope = this.add.container(doorX(DOORS.booking), PATH_Y - TILE, [
      this.add.rectangle(0, 0, 8, 6, PALETTE.ink),
      this.add.rectangle(0, 0, 6, 4, PALETTE.async),
    ]);
    this.tweens.chain({
      targets: envelope,
      loop: -1,
      loopDelay: 800,
      tweens: [
        { y: PATH_Y, duration: 300 },
        { x: doorX(DOORS.kafka), duration: 1600 },
        { y: PATH_Y - TILE, duration: 300, yoyo: true, hold: 600 },
        { x: doorX(DOORS.payment), duration: 1600 },
        { y: PATH_Y - TILE, duration: 300 },
        { x: doorX(DOORS.booking), y: PATH_Y - TILE, duration: 0 },
      ],
    });
  }
}
