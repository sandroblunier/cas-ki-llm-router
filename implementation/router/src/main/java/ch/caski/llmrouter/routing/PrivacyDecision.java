package ch.caski.llmrouter.routing;

import java.util.List;
import java.util.Map;

/**
 * Gültiges Ergebnis von Entscheid 1.
 *
 * @param confidence Konfidenz laut System One (1 − H(p)/ln N, nicht kalibriert);
 *                   nur zur Information, die Schwelle gilt für P(D0)
 */
public record PrivacyDecision(PrivacyLevel level,
                              Map<PrivacyLevel, Double> probabilities,
                              Double confidence,
                              List<String> piiTypes) {

    public double probability(PrivacyLevel l) {
        return probabilities.getOrDefault(l, 0.0);
    }
}
