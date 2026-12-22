import { computed, inject, Service, signal } from '@angular/core';
import { Subscription } from 'rxjs';
import { RouteResponse } from '../router/route.model';
import { RouterApi } from '../router/router-api';

export interface Exchange {
  id: number;
  prompt: string;
  dryRun: boolean;
  state: 'pending' | 'done' | 'failed' | 'cancelled';
  response?: RouteResponse;
  error?: string;
}

/**
 * Sichtbarer Verlauf, nur im Arbeitsspeicher der Seite. An den Router geht immer
 * nur die aktuelle Nachricht, nie der Verlauf (Design v2, Abschnitt 13).
 */
@Service()
export class ChatStore {
  private readonly api = inject(RouterApi);
  private readonly _exchanges = signal<Exchange[]>([]);
  private running?: { id: number; subscription: Subscription };
  private nextId = 1;

  readonly exchanges = this._exchanges.asReadonly();
  readonly pending = computed(() => this._exchanges().some((e) => e.state === 'pending'));

  /** Sendet eine Anfrage; false, wenn der Text leer ist oder schon eine läuft. */
  send(text: string, dryRun: boolean): boolean {
    const prompt = text.trim();
    if (!prompt || this.pending()) {
      return false;
    }
    const id = this.nextId++;
    this._exchanges.update((list) => [...list, { id, prompt, dryRun, state: 'pending' }]);
    const subscription = this.api.route({ prompt, dryRun }).subscribe({
      next: (response) => this.patch(id, { state: 'done', response }),
      error: (e: Error) => this.patch(id, { state: 'failed', error: e.message }),
    });
    this.running = { id, subscription };
    return true;
  }

  /** Beendet nur das Warten im Browser; der Router rechnet zu Ende. */
  cancel(): void {
    if (this.running && this.pending()) {
      this.running.subscription.unsubscribe();
      this.patch(this.running.id, { state: 'cancelled' });
    }
  }

  clear(): void {
    this.running?.subscription.unsubscribe();
    this.running = undefined;
    this._exchanges.set([]);
  }

  private patch(id: number, change: Partial<Exchange>): void {
    this._exchanges.update((list) => list.map((e) => (e.id === id ? { ...e, ...change } : e)));
  }
}
