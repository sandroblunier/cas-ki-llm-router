import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { catchError, Observable, of, throwError } from 'rxjs';
import { RouteRequest, RouteResponse } from './route.model';

/** Aufruf fehlgeschlagen, ohne dass der Router einen Entscheid geliefert hat. */
export class RouterCallError extends Error {}

/**
 * Ruft den Router über den Proxy auf. Den Header X-API-Key setzt der Proxy
 * (nginx bzw. Entwicklungsserver); im Browser ist der Schlüssel nie vorhanden.
 */
@Service()
export class RouterApi {
  private readonly http = inject(HttpClient);

  route(request: RouteRequest): Observable<RouteResponse> {
    return this.http.post<RouteResponse>('/api/route', request).pipe(
      catchError((e: HttpErrorResponse) => {
        // 503 mit Status ERROR ist ein regulärer Entscheid: lokales Modell nicht verfügbar
        if (isRouteResponse(e.error)) {
          return of(e.error);
        }
        return throwError(() => new RouterCallError(errorText(e.status)));
      }),
    );
  }
}

function isRouteResponse(body: unknown): body is RouteResponse {
  return typeof body === 'object' && body !== null && 'status' in body && 'reasons' in body;
}

function errorText(status: number): string {
  switch (status) {
    case 0:
      return 'Keine Verbindung zum Chatbot-Server. Prüfe, ob er noch läuft, und sende die Anfrage erneut.';
    case 400:
      return 'Der Router hat die Anfrage als ungültig abgelehnt (HTTP 400).';
    case 401:
      return 'Der Router lehnt den API-Schlüssel des Proxys ab (HTTP 401). ROUTER_API_KEY des Chatbots muss einem Wert aus ROUTER_API_KEYS des Routers entsprechen.';
    case 413:
      return 'Die Anfrage ist zu lang (HTTP 413). Kürze den Text.';
    case 504:
      return 'Der Router hat nicht rechtzeitig geantwortet (HTTP 504).';
    case 500:
    case 502:
    case 503:
      return `Der Router ist nicht erreichbar oder hat einen internen Fehler (HTTP ${status}). Prüfe, ob er läuft.`;
    default:
      return `Unerwartete Antwort des Routers (HTTP ${status}).`;
  }
}
