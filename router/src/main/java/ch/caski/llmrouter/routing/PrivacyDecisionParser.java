package ch.caski.llmrouter.routing;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Liest und validiert die Antwort auf die choice-Frage von Entscheid 1
 * (System One, {@code answers.<frage>}). Jede Abweichung vom erwarteten Format
 * gilt als ungültige Ausgabe und führt zur lokalen Route.
 */
public class PrivacyDecisionParser {

    private final double sumTolerance;

    public PrivacyDecisionParser(double sumTolerance) {
        this.sumTolerance = sumTolerance;
    }

    public PrivacyDecision parse(JsonNode answer) {
        if (answer == null || !answer.isObject()) {
            throw new InvalidDecisionException("Antwort auf die Datenschutzfrage fehlt");
        }
        if (!"choice".equals(answer.path("type").asText())) {
            throw new InvalidDecisionException("Antwort ist nicht vom Typ choice");
        }
        PrivacyLevel level = parseLevel(answer.path("choice"));

        JsonNode probsNode = answer.path("probabilities");
        if (!probsNode.isObject()) {
            throw new InvalidDecisionException("Feld probabilities fehlt");
        }
        Map<PrivacyLevel, Double> probs = new EnumMap<>(PrivacyLevel.class);
        double sum = 0;
        for (PrivacyLevel l : PrivacyLevel.values()) {
            JsonNode p = probsNode.get(l.name());
            if (p == null || !p.isNumber()) {
                throw new InvalidDecisionException("Wahrscheinlichkeit für " + l + " fehlt");
            }
            double v = p.doubleValue();
            if (Double.isNaN(v) || v < 0.0 || v > 1.0) {
                throw new InvalidDecisionException("Wahrscheinlichkeit für " + l + " ausserhalb [0, 1]: " + v);
            }
            probs.put(l, v);
            sum += v;
        }
        if (Math.abs(sum - 1.0) > sumTolerance) {
            throw new InvalidDecisionException("Summe der Wahrscheinlichkeiten ist " + sum + ", erwartet 1.0");
        }

        PrivacyLevel argmax = PrivacyLevel.D0;
        for (PrivacyLevel l : PrivacyLevel.values()) {
            if (probs.get(l) > probs.get(argmax)) {
                argmax = l;
            }
        }
        if (probs.get(level) < probs.get(argmax)) {
            throw new InvalidDecisionException("choice " + level
                    + " widerspricht den Wahrscheinlichkeiten (höchste: " + argmax + ")");
        }

        JsonNode c = answer.path("confidence");
        Double confidence = c.isNumber() ? c.doubleValue() : null;

        // PII-Arten liefert die choice-Frage nicht; folgt bei Bedarf als eigene noul-Fragen.
        return new PrivacyDecision(level, probs, confidence, List.of());
    }

    private static PrivacyLevel parseLevel(JsonNode node) {
        if (!node.isTextual()) {
            throw new InvalidDecisionException("Feld choice fehlt");
        }
        try {
            return PrivacyLevel.valueOf(node.asText().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidDecisionException("Unbekannte Datenschutzstufe: " + node.asText());
        }
    }
}
