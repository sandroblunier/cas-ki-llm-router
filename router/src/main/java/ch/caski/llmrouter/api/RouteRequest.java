package ch.caski.llmrouter.api;

/**
 * Anfrage an POST /route. Absichtlich ohne autoConfirm (Design v2, Abschnitt 11.3).
 *
 * @param prompt die aktuelle Einzelanfrage
 * @param dryRun nur klassifizieren, kein Antwortmodell aufrufen
 */
public record RouteRequest(String prompt, boolean dryRun) {
}
