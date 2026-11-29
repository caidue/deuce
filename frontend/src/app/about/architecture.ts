import { Component } from '@angular/core';
import { Icon, IconName } from '../ui/icons';

/** What runs behind the map: the services, the infrastructure and the rules the code follows. */
@Component({
  selector: 'deuce-architecture',
  imports: [Icon],
  template: `
    <header>
      <div class="eyebrow">Under the hood</div>
      <h2>The system behind the map</h2>
      <p>Ten Quarkus services on Java 25, each with its own Postgres database, talking over REST and Kafka. Every packet
        on the map is a step one of them reported; the lab replays nothing it did not see.</p>
    </header>

    <div class="services">
      @for (s of services; track s.name) {
        <article>
          <div class="top">
            <span class="ic" [attr.data-solid]="s.solid"><deuce-icon [name]="s.icon" [size]="16" /></span>
            <code>:{{ s.port }}</code>
          </div>
          <h3>{{ s.name }}</h3>
          <p>{{ s.role }}</p>
        </article>
      }
    </div>

    <div class="infra">
      @for (i of infra; track i.name) {
        <div class="item">
          <deuce-icon [name]="i.icon" [size]="16" />
          <div>
            <strong>{{ i.name }}</strong>
            <span>{{ i.role }}</span>
          </div>
        </div>
      }
    </div>

    <div class="rules">
      @for (r of rules; track r.title) {
        <div class="rule">
          <h3>{{ r.title }}</h3>
          <p>{{ r.text }}</p>
        </div>
      }
    </div>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: 18px;
      padding: 22px 24px 24px;
    }
    h2 {
      font-size: 22px;
      font-weight: 750;
      letter-spacing: -0.02em;
      margin: 4px 0 6px;
    }
    header p {
      max-width: 78ch;
      color: var(--ink-2);
      font-size: 13.5px;
    }
    .services {
      display: grid;
      grid-template-columns: repeat(5, minmax(0, 1fr));
      gap: 10px;
    }
    article {
      display: flex;
      flex-direction: column;
      gap: 6px;
      padding: 12px;
      border: 1px solid var(--line);
      border-radius: 11px;
      background: var(--surface);
      transition:
        transform 0.2s,
        box-shadow 0.2s,
        border-color 0.2s;
    }
    article:hover {
      transform: translateY(-2px);
      border-color: var(--edge);
      box-shadow: var(--lift-lg);
    }
    .top {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }
    .ic {
      width: 30px;
      height: 30px;
      border-radius: 8px;
      border: 1.25px solid var(--edge);
      background: var(--top);
      display: grid;
      place-items: center;
    }
    code {
      font-size: 11px;
      color: var(--muted);
    }
    h3 {
      font: 700 12.5px/1.2 var(--mono);
    }
    article p,
    .rule p {
      font-size: 12.5px;
      line-height: 1.45;
      color: var(--ink-2);
    }
    .infra {
      display: grid;
      grid-template-columns: repeat(4, minmax(0, 1fr));
      gap: 8px 18px;
      padding: 14px 16px;
      border-radius: 12px;
      background: var(--inverse);
      color: var(--inverse-fg);
    }
    .item {
      display: flex;
      gap: 10px;
      align-items: flex-start;
    }
    .item deuce-icon {
      margin-top: 2px;
      color: var(--inverse-accent);
    }
    .item strong {
      display: block;
      font: 700 12.5px/1.3 var(--mono);
    }
    .item span {
      font-size: 12px;
      color: var(--inverse-muted);
    }
    .rules {
      display: grid;
      grid-template-columns: repeat(4, minmax(0, 1fr));
      gap: 10px;
    }
    @media (max-width: 1100px) {
      .services {
        grid-template-columns: repeat(3, minmax(0, 1fr));
      }
      .infra,
      .rules {
        grid-template-columns: repeat(2, minmax(0, 1fr));
      }
    }
    @media (max-width: 640px) {
      .services,
      .infra,
      .rules {
        grid-template-columns: minmax(0, 1fr);
      }
    }
    .rule {
      padding: 12px 14px;
      border-left: 3px solid var(--brand-hover);
      background: var(--surface-2);
      border-radius: 0 10px 10px 0;
    }
    .rule h3 {
      font: 700 13px/1.3 var(--sans);
      margin-bottom: 4px;
    }
  `,
})
export class Architecture {
  protected readonly services: { name: string; port: number; role: string; icon: IconName; solid: string }[] = [
    { name: 'gateway', port: 8080, role: 'Routes every client request; rate-limits each player with a token bucket in Redis.', icon: 'shield', solid: 'stone' },
    { name: 'booking-service', port: 8101, role: 'Courts: holds, confirms, releases; the indoor waitlist when it rains.', icon: 'court', solid: 'green' },
    { name: 'player-service', port: 8102, role: 'Memberships, ratings and the weekly booking quota.', icon: 'user', solid: 'blue' },
    { name: 'payment-service', port: 8103, role: 'Charges, refunds and payouts against a payment provider.', icon: 'card', solid: 'gold' },
    { name: 'saga-orchestrator', port: 8104, role: 'The orchestrated sagas, as Temporal workflows.', icon: 'flow', solid: 'lavender' },
    { name: 'notification-service', port: 8105, role: 'Tells players what happened, from Kafka, through an inbox.', icon: 'bell', solid: 'peach' },
    { name: 'weather-service', port: 8106, role: 'Publishes rain on the outdoor courts as an event.', icon: 'cloud', solid: 'sky' },
    { name: 'lab-service', port: 8107, role: 'Runs scenarios, injects faults, checks invariants, streams steps.', icon: 'pulse', solid: 'coral' },
    { name: 'tournament-service', port: 8108, role: 'Entry lists decided under a row lock, served from Redis.', icon: 'trophy', solid: 'pink' },
    { name: 'coaching-service', port: 8109, role: 'Coach lessons: a pivot saga on Temporal.', icon: 'cap', solid: 'teal' },
  ];

  protected readonly infra: { name: string; role: string; icon: IconName }[] = [
    { name: 'Kafka + Debezium', role: 'Transactional outbox: events leave with the commit, never without it', icon: 'layers' },
    { name: 'Postgres', role: 'One database and login per service, logical WAL for CDC', icon: 'database' },
    { name: 'Temporal', role: 'Durable workflows with retries for the orchestrated sagas', icon: 'clock' },
    { name: 'Redis', role: 'Rate-limit buckets, the indoor waitlist, tournament boards', icon: 'bolt' },
    { name: 'Toxiproxy', role: 'Latency and cut links between services, on demand', icon: 'scissors' },
    { name: 'Apicurio', role: 'Schema registry: event schemas checked for compatibility in CI', icon: 'shield' },
    { name: 'Kubernetes', role: 'k3d and Helm locally; the same images run everywhere (Jib)', icon: 'cube' },
    { name: 'OpenTelemetry', role: 'Traces follow a booking through REST, the outbox and Kafka', icon: 'pulse' },
  ];

  protected readonly rules: { title: string; text: string }[] = [
    { title: 'Hexagonal, one use case per endpoint', text: 'Ports and adapters in every service; ArchUnit fails the build when a use case calls another.' },
    { title: 'Exactly-once effects', text: 'Outbox on the way out, inbox on the way in: a redelivered event never charges twice.' },
    { title: 'Contracts, tested', text: 'Pact for every REST and message contract; the schema registry rejects breaking event changes.' },
    { title: 'Measured, then claimed', text: 'Testcontainers system tests run all eight sagas; Gatling load tests and the lab’s invariants keep them honest.' },
  ];
}
