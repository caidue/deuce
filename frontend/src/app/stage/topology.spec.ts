import { topology, viaKafka } from './topology';

describe('topology', () => {
  it('puts the orchestrator and Temporal on the map only for orchestrated sagas', () => {
    const epic = topology('PAYMENT_DECLINED', 'epic');
    expect([...epic.nodes]).toEqual(expect.arrayContaining(['orchestrator', 'temporal', 'booking', 'player', 'payment']));
    expect(epic.links.map((l) => l.id)).toEqual(
      expect.arrayContaining(['orchestrator>booking', 'orchestrator>player', 'orchestrator>payment']),
    );
    expect(epic.conductor).toBe('orchestrator');

    const anthology = topology('PAYMENT_DECLINED', 'anthology');
    expect(anthology.nodes.has('orchestrator')).toBe(false);
    expect([...anthology.pipes]).toEqual(expect.arrayContaining(['booking', 'player', 'payment']));
  });

  it('chains the services by REST in Phone Tag', () => {
    const ids = topology('EVERYONE_PAYS', 'phone-tag').links.map((l) => l.id);
    expect(ids).toEqual(expect.arrayContaining(['booking>player', 'player>payment', 'payment>booking']));
  });

  it('puts network faults on the orchestrator-to-payment link, which choreography does not use', () => {
    expect(topology('BANK_UNREACHABLE', 'epic').faultLink?.id).toBe('orchestrator>payment');
    expect(topology('BANK_UNREACHABLE', 'anthology').faultLink).toBeNull();
    expect(topology('PAYMENT_DECLINED', 'epic').faultLink).toBeNull();
  });

  it('shows weather in the rain, Redis in the rush, and the lesson and cup with their own services', () => {
    expect(topology('RAIN', 'epic').nodes.has('weather')).toBe(true);
    expect(topology('RUSH_HOUR', 'anthology').nodes.has('redis')).toBe(true);
    expect(topology('LESSON_DECLINED', 'lesson').conductor).toBe('coaching');
    expect(topology('LESSON_DECLINED', 'lesson').nodes.has('player')).toBe(false);
    expect([...topology('TOURNAMENT_ENTRIES', 'tournament').nodes]).toEqual(
      expect.arrayContaining(['tournament', 'postgres', 'redis']),
    );
  });

  it('sends events up a pipe, along the Kafka shelf and down another pipe', () => {
    const route = viaKafka('booking', 'player');
    expect(route).toHaveLength(4);
    expect(route[1].y).toBe(route[2].y);
    expect(route[1].y).toBeLessThan(route[0].y);
  });
});
