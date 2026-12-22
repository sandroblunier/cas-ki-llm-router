import { TestBed } from '@angular/core/testing';
import { Subject } from 'rxjs';
import { RouteResponse } from '../router/route.model';
import { RouterApi } from '../router/router-api';
import { ChatStore } from './chat-store';

describe('ChatStore', () => {
  let calls: Subject<RouteResponse>[];
  let requests: unknown[];
  let store: ChatStore;

  beforeEach(() => {
    calls = [];
    requests = [];
    const route = (request: unknown) => {
      requests.push(request);
      const s = new Subject<RouteResponse>();
      calls.push(s);
      return s;
    };
    TestBed.configureTestingModule({ providers: [{ provide: RouterApi, useValue: { route } }] });
    store = TestBed.inject(ChatStore);
  });

  const answer = { status: 'ANSWERED' } as RouteResponse;

  it('sendet nur die aktuelle Nachricht, nie den Verlauf', () => {
    store.send('eins', false);
    calls[0].next(answer);
    store.send('  zwei ', true);
    expect(requests).toEqual([
      { prompt: 'eins', dryRun: false },
      { prompt: 'zwei', dryRun: true },
    ]);
  });

  it('lässt nur eine Anfrage gleichzeitig und keinen leeren Text zu', () => {
    expect(store.send('   ', false)).toBe(false);
    expect(store.send('eins', false)).toBe(true);
    expect(store.send('zwei', false)).toBe(false);
    expect(requests).toHaveLength(1);
  });

  it('ignoriert nach dem Abbrechen eine späte Antwort', () => {
    store.send('eins', false);
    store.cancel();
    calls[0].next(answer);
    expect(store.exchanges()[0].state).toBe('cancelled');
    expect(store.pending()).toBe(false);
  });

  it('zeigt Fehler und gibt die Eingabe frei', () => {
    store.send('eins', false);
    calls[0].error(new Error('kaputt'));
    expect(store.exchanges()[0]).toMatchObject({ state: 'failed', error: 'kaputt' });
    expect(store.pending()).toBe(false);
  });

  it('Leeren verwirft auch die laufende Anfrage', () => {
    store.send('eins', false);
    store.clear();
    calls[0].next(answer);
    expect(store.exchanges()).toEqual([]);
  });
});
