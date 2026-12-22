import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { RouterApi, RouterCallError } from './router-api';

describe('RouterApi', () => {
  let api: RouterApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(RouterApi);
    http = TestBed.inject(HttpTestingController);
  });

  const call = () => firstValueFrom(api.route({ prompt: 'x', dryRun: false }));

  it('sendet keinen API-Schlüssel', () => {
    void call();
    const req = http.expectOne('/api/route');
    expect(req.request.headers.has('X-API-Key')).toBe(false);
    req.flush({});
  });

  it('behandelt 503 mit Status ERROR als Entscheid', async () => {
    const result = call();
    const body = { id: '1', status: 'ERROR', reasons: { reason: 'FEHLER' } };
    http.expectOne('/api/route').flush(body, { status: 503, statusText: 'x' });
    await expect(result).resolves.toMatchObject({ status: 'ERROR' });
  });

  it.each([
    [401, 'ROUTER_API_KEY'],
    [413, 'zu lang'],
    [502, 'nicht erreichbar'],
    [503, 'nicht erreichbar'],
    [504, 'nicht rechtzeitig'],
  ])('HTTP %i ergibt eine verständliche Meldung', async (status, text) => {
    const result = call();
    http.expectOne('/api/route').flush('<html>', { status, statusText: 'x' });
    await expect(result).rejects.toThrow(text);
    await expect(result).rejects.toBeInstanceOf(RouterCallError);
  });
});
