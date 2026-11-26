import { Injectable } from '@angular/core';
import { ComparisonRow, LiveEvent, RunRecording, RunView, SagaStep, SagaType, Scenario } from './lab-types';

/** lab-service over HTTP. Relative URLs: the dev server proxies /lab (proxy.conf.json), later the gateway. */
@Injectable({ providedIn: 'root' })
export class LabApi {
  async startRun(scenario: Scenario, sagaType: SagaType): Promise<string> {
    const response = await fetch('/lab/runs', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ scenario, sagaType }),
    });
    if (!response.ok) throw new Error(`lab-service answered ${response.status}`);
    return ((await response.json()) as { runId: string }).runId;
  }

  async runs(limit = 20): Promise<RunView[]> {
    return this.get(`/lab/runs?limit=${limit}`);
  }

  async recording(runId: string): Promise<RunRecording> {
    return this.get(`/lab/runs/${runId}`);
  }

  async comparison(): Promise<ComparisonRow[]> {
    return this.get('/lab/comparison');
  }

  async steps(sagaId: string): Promise<SagaStep[]> {
    return this.get(`/lab/sagas/${sagaId}/steps`);
  }

  /** Server-Sent Events; EventSource reconnects by itself. Returns a function that closes the stream. */
  stream(onEvent: (event: LiveEvent) => void, onStatus: (connected: boolean) => void): () => void {
    const source = new EventSource('/lab/stream');
    source.onopen = () => onStatus(true);
    source.onerror = () => onStatus(false);
    source.onmessage = (message) => onEvent(JSON.parse(message.data) as LiveEvent);
    return () => source.close();
  }

  private async get<T>(url: string): Promise<T> {
    const response = await fetch(url);
    if (!response.ok) throw new Error(`lab-service answered ${response.status} for ${url}`);
    return (await response.json()) as T;
  }
}
