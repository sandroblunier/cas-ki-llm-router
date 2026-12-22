import { RouteResponse } from './route.model';
import { describeRouting } from './routing-text';

function response(change: Partial<RouteResponse>): RouteResponse {
  return {
    id: '1',
    status: 'ANSWERED',
    privacyLevel: 'D0',
    target: 'LOCAL_COMPLEX',
    model: 'gemma3:4b',
    reasons: { reason: 'STUFE' },
    timings: { decisionMs: 1, totalMs: 1 },
    ...change,
  };
}

describe('describeRouting', () => {
  it('sicheres D0 geht in die Cloud', () => {
    const t = describeRouting(response({ target: 'CLOUD', reasons: { reason: 'D0_CLOUD' } }));
    expect(t).toMatchObject({ cloud: true, route: 'Cloud', problem: false });
  });

  it.each([
    ['D1', 'Personendaten'],
    ['D2', 'Besonders schützenswerte'],
    ['D3', 'Vertrauliche Geschäftsinformationen'],
  ] as const)('%s bleibt lokal und nennt die Stufe', (privacyLevel, name) => {
    const t = describeRouting(response({ privacyLevel }));
    expect(t).toMatchObject({ cloud: false, route: 'Lokal', problem: false });
    expect(t.explanation).toContain(name);
  });

  it('unterscheidet Ausfall der Cloud und Ausfall der Prüfung', () => {
    const reasons = { reason: 'FEHLER' } as const;
    expect(describeRouting(response({ reasons })).explanation).toContain('Cloud-Modell');
    const check = describeRouting(response({ reasons, privacyLevel: undefined }));
    expect(check.explanation).toContain('Datenschutzprüfung');
    expect(check.problem).toBe(true);
  });

  it('behauptet bei D0 und Totalausfall nicht, dass nichts in die Cloud ging', () => {
    const reasons = { reason: 'FEHLER' } as const;
    const d0 = describeRouting(response({ status: 'ERROR', reasons }));
    const d1 = describeRouting(response({ status: 'ERROR', reasons, privacyLevel: 'D1' }));
    expect(d0.explanation).not.toContain('Cloud');
    expect(d1.explanation).toContain('nicht in die Cloud');
  });

  it('formuliert den Dry Run im Konjunktiv', () => {
    expect(describeRouting(response({ status: 'DRY_RUN' })).route).toBe('Bliebe lokal');
  });
});
