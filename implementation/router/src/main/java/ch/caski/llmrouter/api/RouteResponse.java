package ch.caski.llmrouter.api;

import ch.caski.llmrouter.routing.PrivacyLevel;
import ch.caski.llmrouter.routing.Reason;
import ch.caski.llmrouter.routing.Target;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.Map;

/** Antwort von POST /route (Design v2, Tabelle 12; ohne Komplexität in Schritt 1). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RouteResponse(String id,
                            Status status,
                            PrivacyLevel privacyLevel,
                            Target target,
                            String model,
                            Reasons reasons,
                            String answer,
                            Timings timings) {

    public enum Status {
        /** Nur klassifiziert, kein Antwortmodell aufgerufen. */
        DRY_RUN,
        /** Eine Modellantwort wurde erzeugt. */
        ANSWERED,
        /** Das lokale Modell war nicht verfügbar; keine Antwort, keine Cloud. */
        ERROR
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Reasons(Reason reason,
                          String detail,
                          Double cloudProbability,
                          Double privacyConfidence,
                          List<String> piiTypes,
                          Map<PrivacyLevel, Double> privacyProbabilities) {
    }

    /** Latenzen in Millisekunden, für die Messung von Entscheid 1 und das Timeout. */
    public record Timings(long decisionMs, Long answerMs, long totalMs) {
    }
}
