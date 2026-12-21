package ch.caski.llmrouter.routing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Liest und validiert die JSON-Ausgabe von Entscheid 1. Jede Abweichung vom
 * erwarteten Format gilt als ungültige Ausgabe und führt zur lokalen Route.
 */
public class PrivacyDecisionParser {

    private final ObjectMapper mapper;
    private final double sumTolerance;

    public PrivacyDecisionParser(ObjectMapper mapper, double sumTolerance) {
        this.mapper = mapper;
        this.sumTolerance = sumTolerance;
    }

    public PrivacyDecision parse(String raw) {
        JsonNode root;
        try {
            root = mapper.readTree(stripCodeFence(raw));
        } catch (Exception e) {
            throw new InvalidDecisionException("Ausgabe ist kein gültiges JSON");
        }
        if (root == null || !root.isObject()) {
            throw new InvalidDecisionException("Ausgabe ist kein JSON-Objekt");
        }

        PrivacyLevel level = parseLevel(root.path("privacyLevel"));

        JsonNode probsNode = root.path("probabilities");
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
            throw new InvalidDecisionException("privacyLevel " + level
                    + " widerspricht den Wahrscheinlichkeiten (höchste: " + argmax + ")");
        }

        List<String> pii = new ArrayList<>();
        JsonNode piiNode = root.path("piiTypes");
        if (piiNode.isArray()) {
            piiNode.forEach(n -> {
                if (n.isTextual() && !n.asText().isBlank()) {
                    pii.add(n.asText());
                }
            });
        } else if (!piiNode.isMissingNode() && !piiNode.isNull()) {
            throw new InvalidDecisionException("Feld piiTypes ist keine Liste");
        }

        return new PrivacyDecision(level, probs, List.copyOf(pii));
    }

    private static PrivacyLevel parseLevel(JsonNode node) {
        if (!node.isTextual()) {
            throw new InvalidDecisionException("Feld privacyLevel fehlt");
        }
        try {
            return PrivacyLevel.valueOf(node.asText().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidDecisionException("Unbekannte Datenschutzstufe: " + node.asText());
        }
    }

    /** Manche Modelle setzen JSON trotz format-Vorgabe in einen Markdown-Codeblock. */
    static String stripCodeFence(String raw) {
        String s = raw.strip();
        if (s.startsWith("```")) {
            int firstNl = s.indexOf('\n');
            int lastFence = s.lastIndexOf("```");
            if (firstNl > 0 && lastFence > firstNl) {
                return s.substring(firstNl + 1, lastFence).strip();
            }
        }
        return s;
    }
}
