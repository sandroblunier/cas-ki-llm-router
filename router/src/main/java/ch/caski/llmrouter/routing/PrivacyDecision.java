package ch.caski.llmrouter.routing;

import java.util.List;
import java.util.Map;

/** Gültiges Ergebnis von Entscheid 1. */
public record PrivacyDecision(PrivacyLevel level,
                              Map<PrivacyLevel, Double> probabilities,
                              List<String> piiTypes) {

    public double probability(PrivacyLevel l) {
        return probabilities.getOrDefault(l, 0.0);
    }
}
