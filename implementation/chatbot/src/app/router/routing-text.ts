import { PrivacyLevel, RouteResponse } from './route.model';

/** Klartext zu einem Routingentscheid. */
export interface RoutingText {
  /** Wo die Antwort herkommt, z. B. «Lokal beantwortet». */
  route: string;
  /** Warum, in einem Satz. */
  explanation: string;
  cloud: boolean;
  /** Fallback oder Fehler, muss auffallen. */
  problem: boolean;
}

export const LEVEL_NAMES: Record<PrivacyLevel, string> = {
  D0: 'Unkritisch',
  D1: 'Personendaten',
  D2: 'Besonders schützenswerte Personendaten',
  D3: 'Vertrauliche Geschäftsinformationen',
};

export function describeRouting(r: RouteResponse): RoutingText {
  const cloud = r.target === 'CLOUD';
  return {
    cloud,
    route: routeText(r, cloud),
    explanation: explanation(r),
    problem: r.status === 'ERROR' || r.reasons.reason === 'FEHLER',
  };
}

function routeText(r: RouteResponse, cloud: boolean): string {
  switch (r.status) {
    case 'ERROR':
      return 'Keine Antwort';
    case 'DRY_RUN':
      return cloud ? 'Ginge in die Cloud' : 'Bliebe lokal';
    default:
      return cloud ? 'Cloud' : 'Lokal';
  }
}

function explanation(r: RouteResponse): string {
  const level = r.privacyLevel;
  if (r.status === 'ERROR') {
    // Bei D0 kann vorher ein Cloud-Aufruf erfolgt sein; dann keine Aussage dazu machen.
    return level === 'D0'
      ? 'Das lokale Modell ist nicht verfügbar.'
      : 'Das lokale Modell ist nicht verfügbar. Die Anfrage wurde nicht in die Cloud gesendet.';
  }
  switch (r.reasons.reason) {
    case 'D0_CLOUD':
      return 'Der Text ist mit ausreichender Sicherheit unkritisch.';
    case 'STUFE':
      return level ? `Erkannt: ${LEVEL_NAMES[level]}.` : 'Der Text enthält schützenswerte Daten.';
    case 'ZWEIFEL':
      return 'Vermutlich unkritisch, aber nicht sicher genug für die Cloud.';
    case 'FEHLER':
      return level
        ? 'Das Cloud-Modell hat keine Antwort geliefert, darum hat das lokale Modell geantwortet.'
        : 'Die Datenschutzprüfung ist fehlgeschlagen, darum bleibt die Anfrage lokal.';
    default:
      return `Grund: ${r.reasons.reason}`;
  }
}
