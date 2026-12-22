/** Schnittstelle von POST /route des Router-Service (Schritt 1). */

export const PRIVACY_LEVELS = ['D0', 'D1', 'D2', 'D3'] as const;
export type PrivacyLevel = (typeof PRIVACY_LEVELS)[number];

export type Target = 'LOCAL_SIMPLE' | 'LOCAL_MEDIUM' | 'LOCAL_COMPLEX' | 'CLOUD';
export type Status = 'DRY_RUN' | 'ANSWERED' | 'ERROR';
export type Reason = 'FEHLER' | 'STUFE' | 'ZWEIFEL' | 'D0_CLOUD';

export interface RouteRequest {
  prompt: string;
  dryRun: boolean;
}

export interface RouteResponse {
  id: string;
  status: Status;
  /** Fehlt, wenn Entscheid 1 fehlgeschlagen ist. */
  privacyLevel?: PrivacyLevel;
  target: Target;
  model: string;
  reasons: {
    reason: Reason;
    detail?: string;
    cloudProbability?: number;
    privacyConfidence?: number;
    piiTypes?: string[];
    privacyProbabilities?: Partial<Record<PrivacyLevel, number>>;
  };
  answer?: string;
  timings: { decisionMs: number; answerMs?: number; totalMs: number };
}
