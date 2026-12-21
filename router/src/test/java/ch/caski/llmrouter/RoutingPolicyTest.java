package ch.caski.llmrouter;

import ch.caski.llmrouter.routing.DecisionOutcome;
import ch.caski.llmrouter.routing.PrivacyDecision;
import ch.caski.llmrouter.routing.PrivacyLevel;
import ch.caski.llmrouter.routing.Reason;
import ch.caski.llmrouter.routing.RouteDecision;
import ch.caski.llmrouter.routing.RoutingPolicy;
import ch.caski.llmrouter.routing.Target;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RoutingPolicyTest {

    private final RoutingPolicy policy = new RoutingPolicy(0.95);

    @Test
    void fehlerFuehrtZuLokal() {
        RouteDecision r = policy.decide(new DecisionOutcome.Failure("Timeout"));
        assertEquals(Target.LOCAL_COMPLEX, r.target());
        assertEquals(Reason.FEHLER, r.reason());
        assertEquals("Timeout", r.detail());
    }

    @ParameterizedTest
    @EnumSource(value = PrivacyLevel.class, names = {"D1", "D2", "D3"})
    void d1BisD3BleibenLokal(PrivacyLevel level) {
        RouteDecision r = policy.decide(success(level, level, 1.0));
        assertEquals(Target.LOCAL_COMPLEX, r.target());
        assertEquals(Reason.STUFE, r.reason());
    }

    @Test
    void d0UnterSchwelleBleibtLokal() {
        RouteDecision r = policy.decide(success(PrivacyLevel.D0, PrivacyLevel.D0, 0.9499));
        assertEquals(Target.LOCAL_COMPLEX, r.target());
        assertEquals(Reason.ZWEIFEL, r.reason());
    }

    @Test
    void d0AufSchwelleGehtInDieCloud() {
        RouteDecision r = policy.decide(success(PrivacyLevel.D0, PrivacyLevel.D0, 0.95));
        assertEquals(Target.CLOUD, r.target());
        assertEquals(Reason.D0_CLOUD, r.reason());
    }

    @Test
    void nanWahrscheinlichkeitBleibtLokal() {
        RouteDecision r = policy.decide(success(PrivacyLevel.D0, PrivacyLevel.D0, Double.NaN));
        assertEquals(Target.LOCAL_COMPLEX, r.target());
    }

    private static DecisionOutcome success(PrivacyLevel level, PrivacyLevel top, double p) {
        Map<PrivacyLevel, Double> probs = new EnumMap<>(PrivacyLevel.class);
        for (PrivacyLevel l : PrivacyLevel.values()) {
            probs.put(l, l == top ? p : (1.0 - p) / 3);
        }
        return new DecisionOutcome.Success(new PrivacyDecision(level, probs, null, List.of()));
    }
}
