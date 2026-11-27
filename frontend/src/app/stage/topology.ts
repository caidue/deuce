import { RunType, Scenario, SagaType, saga, scenarioKind } from '../lab/lab-types';
import { IconName } from '../ui/icons';
import { Plan, Point, elbow, place, polygon, roundedRect } from './iso';

/**
 * The system map (docs/VISUAL_DESIGN.md): every component Deuce runs, at a fixed place on an isometric floor. A
 * scenario and a saga choose which of them take part and how they talk: REST links on the floor, Kafka as the shelf
 * above the services, with a pipe down to each service that produces or consumes events.
 */
export type NodeId =
  | 'players'
  | 'gateway'
  | 'booking'
  | 'player'
  | 'payment'
  | 'orchestrator'
  | 'coaching'
  | 'tournament'
  | 'temporal'
  | 'postgres'
  | 'redis'
  | 'notification'
  | 'weather';

export interface Theme {
  top: string;
  side: string;
  dark: string;
}

export interface StageNode {
  id: NodeId;
  /** Short name on the chip under the node. */
  name: string;
  /** The component's real name, for the tooltip. */
  service: string;
  /** One line for the tooltip: what the component does. */
  role: string;
  /** Technology and port, for the tooltip. */
  tech: string;
  /** Plan position (u, v); the screen position is derived. */
  u: number;
  v: number;
  plan: Plan;
  height: number;
  theme: Theme;
  icon: IconName;
  /** Has a pipe to the Kafka shelf (produces or consumes events). */
  kafka: boolean;
}

/** Screen position of plan (0, 0) in the stage's viewBox. */
export const ORIGIN: Point = { x: 455, y: 286 };
export const VIEW = { x: 0, y: 30, width: 1000, height: 502 };
/** The Kafka shelf: its front edge's height on screen, and how far it spans. */
export const SHELF = { y: 98, x1: 52, x2: 964, depth: 22, thickness: 9 };
/** Record cells on the shelf: Kafka's append-only log, one cell per event. */
export const RECORDS = 21;

const BOX = roundedRect(2.1, 2.1, 0.22);
const HEX = polygon(1.25, 6, Math.PI / 6);
const CYLINDER = polygon(0.82, 28);
const PLATFORM = roundedRect(2.5, 2.5, 0.5);

const THEMES = {
  stone: { top: '#f1ece3', side: '#e2dacb', dark: '#c6baa6' },
  green: { top: '#e1f1cd', side: '#c5e2a3', dark: '#98c46f' },
  blue: { top: '#dfe9f8', side: '#c2d6f2', dark: '#91afdc' },
  gold: { top: '#fbefc8', side: '#f3dc96', dark: '#d9b75e' },
  lavender: { top: '#ebe5fa', side: '#d5caf2', dark: '#ad9cde' },
  teal: { top: '#d8f1ea', side: '#b5e1d4', dark: '#80c2ae' },
  pink: { top: '#f9e1ea', side: '#efc4d4', dark: '#d697ae' },
  peach: { top: '#fbe7d9', side: '#f4ceb2', dark: '#dea47c' },
  sky: { top: '#e0f2fa', side: '#bfe2f2', dark: '#88c3df' },
  coral: { top: '#fadcd5', side: '#f0bcaf', dark: '#d6897a' },
  slate: { top: '#e1e6f4', side: '#c6cfea', dark: '#95a3cf' },
  paper: { top: '#fffdf8', side: '#eee6d9', dark: '#d2c5b1' },
} satisfies Record<string, Theme>;

export const NODES: StageNode[] = [
  {
    id: 'players', name: 'players', service: 'lab-service (as the client)', role: 'The lab plays the club members: it starts every run as their client',
    tech: 'lab-service · :8107', u: -4.7, v: 9.3, plan: PLATFORM, height: 0.32, theme: THEMES.paper, icon: 'users', kafka: false,
  },
  {
    id: 'gateway', name: 'gateway', service: 'gateway', role: 'The only way in: routes by path, rate-limits each player with a Redis token bucket',
    tech: 'Quarkus · Vert.x proxy · Bucket4j · :8080', u: -2.4, v: 7.0, plan: BOX, height: 0.95, theme: THEMES.stone,
    icon: 'shield', kafka: false,
  },
  {
    id: 'weather', name: 'weather', service: 'weather-service', role: 'Reports rain on the outdoor courts as an event',
    tech: 'Quarkus · Postgres outbox · :8106', u: 9.6, v: -3.0, plan: BOX, height: 0.95, theme: THEMES.sky, icon: 'cloud',
    kafka: true,
  },
  {
    id: 'booking', name: 'booking', service: 'booking-service', role: 'Holds, confirms and releases courts; keeps the indoor waitlist',
    tech: 'Quarkus · Postgres · Redis · outbox · :8101', u: -3.4, v: 0, plan: BOX, height: 1.1, theme: THEMES.green,
    icon: 'court', kafka: true,
  },
  {
    id: 'player', name: 'player', service: 'player-service', role: 'Memberships, ratings and the weekly booking quota',
    tech: 'Quarkus · Postgres · outbox · :8102', u: 0, v: -3.4, plan: BOX, height: 1.1, theme: THEMES.blue, icon: 'user',
    kafka: true,
  },
  {
    id: 'payment', name: 'payment', service: 'payment-service', role: 'Charges, refunds and payouts against a payment provider',
    tech: 'Quarkus · Postgres · outbox · :8103', u: 3.4, v: -6.8, plan: BOX, height: 1.1, theme: THEMES.gold, icon: 'card',
    kafka: true,
  },
  {
    id: 'notification', name: 'notification', service: 'notification-service', role: 'Tells players what happened, from the events on Kafka',
    tech: 'Quarkus · Postgres inbox · :8105', u: 6.8, v: -10.2, plan: BOX, height: 0.95, theme: THEMES.peach, icon: 'bell',
    kafka: true,
  },
  {
    id: 'orchestrator', name: 'orchestrator', service: 'saga-orchestrator', role: 'Runs the orchestrated sagas as Temporal workflows',
    tech: 'Quarkus · Temporal SDK · :8104', u: 3.3, v: 3.3, plan: HEX, height: 1.15, theme: THEMES.lavender, icon: 'flow',
    kafka: true,
  },
  {
    id: 'coaching', name: 'coaching', service: 'coaching-service', role: 'Books coach lessons with a pivot saga on Temporal',
    tech: 'Quarkus · Temporal · Postgres · :8109', u: 3.3, v: 3.3, plan: HEX, height: 1.15, theme: THEMES.teal, icon: 'cap',
    kafka: true,
  },
  {
    id: 'tournament', name: 'tournament', service: 'tournament-service', role: 'Entry lists: a Postgres row lock decides, Redis serves the board',
    tech: 'Quarkus · Postgres · Redis · :8108', u: 3.3, v: 3.3, plan: HEX, height: 1.15, theme: THEMES.pink, icon: 'trophy',
    kafka: true,
  },
  {
    id: 'temporal', name: 'temporal', service: 'temporal', role: 'Durable workflow engine: retries activities until they succeed',
    tech: 'Temporal server · :7233', u: 7.3, v: 3.3, plan: CYLINDER, height: 0.75, theme: THEMES.lavender, icon: 'clock',
    kafka: false,
  },
  {
    id: 'postgres', name: 'postgres', service: 'postgres', role: 'One database and login per service; the tournament row lock lives here',
    tech: 'PostgreSQL · wal_level=logical · :5432', u: 7.3, v: 3.3, plan: CYLINDER, height: 0.75, theme: THEMES.slate,
    icon: 'database', kafka: false,
  },
  {
    id: 'redis', name: 'redis', service: 'redis', role: 'Token buckets of the gateway; the tournament board as a sorted set',
    tech: 'Redis · :6379', u: 3.6, v: 7.3, plan: CYLINDER, height: 0.75, theme: THEMES.coral, icon: 'bolt', kafka: false,
  },
];

export const NODE = Object.fromEntries(NODES.map((n) => [n.id, n])) as Record<NodeId, StageNode>;

export function at(id: NodeId): Point {
  const n = NODE[id];
  return place(n.u, n.v, ORIGIN);
}

/** The point on top of a node, where its Kafka pipe starts and where badges sit. */
export function topOf(id: NodeId): Point {
  const p = at(id);
  return { x: p.x, y: p.y - NODE[id].height * 30 };
}

export type LinkKind = 'rest' | 'client' | 'store';

export interface Link {
  id: string;
  from: NodeId;
  to: NodeId;
  kind: LinkKind;
  points: Point[];
}

/** Which way each link bends (first along u or v), chosen so no link crosses a node. */
const BENDS: Record<string, 'u' | 'v'> = {
  'players>gateway': 'u',
  'gateway>booking': 'v',
  'gateway>coaching': 'u',
  'gateway>tournament': 'v',
  'gateway>redis': 'u',
  'orchestrator>booking': 'u',
  'orchestrator>player': 'u',
  'orchestrator>payment': 'v',
  'orchestrator>temporal': 'u',
  'coaching>booking': 'u',
  'coaching>payment': 'v',
  'coaching>temporal': 'u',
  'booking>player': 'u',
  'player>payment': 'u',
  'payment>booking': 'v',
  'tournament>postgres': 'u',
  'tournament>redis': 'v',
};

export function link(from: NodeId, to: NodeId, kind: LinkKind = 'rest'): Link {
  const forward = BENDS[`${from}>${to}`];
  const backward = BENDS[`${to}>${from}`];
  const points = forward
    ? elbow(at(from), at(to), forward)
    : backward
      ? [...elbow(at(to), at(from), backward)].reverse()
      : elbow(at(from), at(to), 'u');
  return { id: `${from}>${to}`, from, to, kind, points };
}

/** What a run shows: the components that take part and the links between them. */
export interface Topology {
  nodes: Set<NodeId>;
  links: Link[];
  /** Nodes with a visible Kafka pipe. */
  pipes: Set<NodeId>;
  /** The component that drives the saga: the orchestrator, coaching-service, or none (choreography). */
  conductor: NodeId | null;
  /** Network faults of this scenario sit on this link (Toxiproxy, ADR 0011). */
  faultLink: Link | null;
  /** How the saga's services talk: REST calls (sync) or events on Kafka (async). */
  sync: boolean;
  orchestrated: boolean;
}

const FAULT_SCENARIOS: Scenario[] = ['MUDDY_ROAD', 'BANK_UNREACHABLE'];

export function topology(scenario: Scenario, run: RunType): Topology {
  const kind = scenarioKind(scenario);
  if (kind === 'tournament') {
    return {
      nodes: new Set<NodeId>(['players', 'gateway', 'tournament', 'postgres', 'redis', 'notification']),
      links: [
        link('players', 'gateway', 'client'),
        link('gateway', 'tournament', 'client'),
        link('tournament', 'postgres', 'store'),
        link('tournament', 'redis', 'store'),
      ],
      pipes: new Set<NodeId>(['tournament', 'notification']),
      conductor: null,
      faultLink: null,
      sync: true,
      orchestrated: false,
    };
  }
  if (kind === 'lesson') {
    return {
      nodes: new Set<NodeId>(['players', 'gateway', 'coaching', 'temporal', 'booking', 'payment', 'notification']),
      links: [
        link('players', 'gateway', 'client'),
        link('gateway', 'coaching', 'client'),
        link('coaching', 'temporal', 'store'),
        link('coaching', 'booking'),
        link('coaching', 'payment'),
      ],
      pipes: new Set<NodeId>(['coaching', 'notification']),
      conductor: 'coaching',
      faultLink: null,
      sync: true,
      orchestrated: true,
    };
  }
  const s = saga(run as SagaType);
  const nodes = new Set<NodeId>(['players', 'gateway', 'booking', 'player', 'payment', 'notification']);
  const links: Link[] = [link('players', 'gateway', 'client'), link('gateway', 'booking', 'client')];
  const pipes = new Set<NodeId>(['booking', 'notification']);
  if (s.orchestrated) {
    nodes.add('orchestrator');
    nodes.add('temporal');
    links.push(link('orchestrator', 'temporal', 'store'));
    if (s.sync) {
      links.push(link('orchestrator', 'booking'), link('orchestrator', 'player'), link('orchestrator', 'payment'));
    } else {
      ['orchestrator', 'player', 'payment'].forEach((id) => pipes.add(id as NodeId));
    }
  } else if (s.sync) {
    // Phone Tag and Time Travel: a call chain, each service calls the next one.
    links.push(link('booking', 'player'), link('player', 'payment'), link('payment', 'booking'));
  } else {
    ['player', 'payment'].forEach((id) => pipes.add(id as NodeId));
  }
  if (scenario === 'RAIN') {
    nodes.add('weather');
    pipes.add('weather');
  }
  if (scenario === 'RUSH_HOUR') {
    nodes.add('redis');
    links.push(link('gateway', 'redis', 'store'));
  }
  const faultLink =
    FAULT_SCENARIOS.includes(scenario) && s.orchestrated ? (links.find((l) => l.id === 'orchestrator>payment') ?? null) : null;
  return {
    nodes,
    links,
    pipes,
    conductor: s.orchestrated ? 'orchestrator' : null,
    faultLink,
    sync: s.sync,
    orchestrated: s.orchestrated,
  };
}

/** The route of an event from one component through Kafka to another: up a pipe, along the shelf, down a pipe. */
export function viaKafka(from: NodeId, to: NodeId): Point[] {
  const a = topOf(from);
  const b = topOf(to);
  const y = SHELF.y + 2;
  return [a, { x: a.x, y }, { x: b.x, y }, b];
}

/** The route of an event into Kafka only (a producer whose consumers are not on the map). */
export function intoKafka(from: NodeId): Point[] {
  const a = topOf(from);
  return [a, { x: a.x, y: SHELF.y + 2 }];
}
