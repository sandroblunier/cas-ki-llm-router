package ch.caski.llmrouter.api;

import org.eclipse.microprofile.openapi.annotations.media.Schema;

/**
 * Anfrage an POST /route. Absichtlich ohne autoConfirm (Design v2, Abschnitt 11.3).
 *
 * @param prompt die aktuelle Einzelanfrage
 * @param dryRun nur klassifizieren, kein Antwortmodell aufrufen
 */
public record RouteRequest(
        @Schema(description = "Die aktuelle Einzelanfrage (ohne Verlauf)",
                example = "Erkläre den Unterschied zwischen TCP und UDP", required = true)
        String prompt,
        @Schema(description = "Nur Entscheid 1 ausführen, kein Antwortmodell aufrufen",
                defaultValue = "false")
        boolean dryRun) {
}
