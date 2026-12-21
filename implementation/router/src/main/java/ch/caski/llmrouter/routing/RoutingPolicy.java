package ch.caski.llmrouter.routing;

import ch.caski.llmrouter.config.RouterConfig;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Vereinfachte Routing-Policy von Schritt 1 (Realisierungsplan, Abschnitt 3.2).
 * Regeln in dieser Reihenfolge, die erste zutreffende gilt:
 * <ol>
 *   <li>Fehler in Entscheid 1 → lokal, FEHLER</li>
 *   <li>D1, D2 oder D3 → lokal, STUFE</li>
 *   <li>D0 mit P(D0) unter der Schwelle → lokal, ZWEIFEL</li>
 *   <li>sicheres D0 → Cloud, D0_CLOUD</li>
 * </ol>
 * Die Cloud ist nur über die letzte Regel erreichbar (positive Freigabe).
 */
@ApplicationScoped
public class RoutingPolicy {

    private final double threshold;

    @Inject
    public RoutingPolicy(RouterConfig config) {
        this(config.privacy().threshold());
    }

    public RoutingPolicy(double threshold) {
        this.threshold = threshold;
    }

    public RouteDecision decide(DecisionOutcome outcome) {
        if (!(outcome instanceof DecisionOutcome.Success success)) {
            String detail = outcome instanceof DecisionOutcome.Failure f ? f.detail() : "Kein Entscheid";
            return new RouteDecision(Target.LOCAL_COMPLEX, Reason.FEHLER, detail);
        }
        PrivacyDecision d = success.decision();
        if (d.level() != PrivacyLevel.D0) {
            return new RouteDecision(Target.LOCAL_COMPLEX, Reason.STUFE, null);
        }
        double p = d.probability(PrivacyLevel.D0);
        if (!(p >= threshold)) {
            return new RouteDecision(Target.LOCAL_COMPLEX, Reason.ZWEIFEL,
                    "P(D0) = " + p + " unter Schwelle " + threshold);
        }
        return new RouteDecision(Target.CLOUD, Reason.D0_CLOUD, null);
    }

    public double threshold() {
        return threshold;
    }
}
