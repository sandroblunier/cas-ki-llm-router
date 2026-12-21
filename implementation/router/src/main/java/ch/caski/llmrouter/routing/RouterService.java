package ch.caski.llmrouter.routing;

import ch.caski.llmrouter.api.RouteResponse;
import ch.caski.llmrouter.api.RouteResponse.Reasons;
import ch.caski.llmrouter.api.RouteResponse.Status;
import ch.caski.llmrouter.api.RouteResponse.Timings;
import ch.caski.llmrouter.model.ModelCallException;
import ch.caski.llmrouter.model.OllamaChatClient;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.jboss.logging.Logger;

import java.util.UUID;

/**
 * Ablauf einer Anfrage in Schritt 1: Entscheid 1 → Routing-Policy → Modellaufruf.
 * Normalisierung und Veto folgen in Schritt 2, Entscheid 2 in Schritt 3.
 *
 * Fehlerverhalten (Design v2, Tabelle 6):
 * - Cloud fällt nach gültiger Freigabe aus → lokales Modell, Grund FEHLER.
 * - Lokales Modell nicht verfügbar → Status ERROR, keine Weiterleitung in die Cloud.
 */
@ApplicationScoped
public class RouterService {

    private static final Logger LOG = Logger.getLogger(RouterService.class);

    @Inject
    PrivacyClassifier classifier;

    @Inject
    RoutingPolicy policy;

    @Inject
    @Named("local")
    OllamaChatClient localModel;

    @Inject
    @Named("cloud")
    OllamaChatClient cloudModel;

    public RouteResponse route(String prompt, boolean dryRun) {
        String id = UUID.randomUUID().toString();
        long start = System.nanoTime();

        DecisionOutcome outcome = classifier.classify(prompt);
        long decisionMs = millisSince(start);
        RouteDecision route = policy.decide(outcome);

        PrivacyDecision decision = outcome instanceof DecisionOutcome.Success s ? s.decision() : null;
        Target target = route.target();
        Reason reason = route.reason();
        String detail = route.detail();

        // Kein Text im Log, nur Metadaten (Grundsatz 7)
        LOG.infof("route id=%s level=%s target=%s reason=%s decisionMs=%d promptLength=%d",
                id, decision == null ? "-" : decision.level(), target, reason, decisionMs, prompt.length());

        if (dryRun) {
            return response(id, Status.DRY_RUN, decision, target, modelFor(target), reason, detail,
                    null, new Timings(decisionMs, null, millisSince(start)));
        }

        long answerStart = System.nanoTime();
        String answer = null;
        if (target.isCloud()) {
            try {
                answer = cloudModel.chat(prompt);
            } catch (ModelCallException e) {
                LOG.warnf("id=%s Cloud-Fehler, Weiterleitung an lokales Modell: %s", id, e.getMessage());
                target = Target.LOCAL_COMPLEX;
                reason = Reason.FEHLER;
                detail = e.getMessage();
            }
        }
        if (answer == null) {
            try {
                answer = localModel.chat(prompt);
            } catch (ModelCallException e) {
                LOG.errorf("id=%s Lokales Modell nicht verfügbar: %s", id, e.getMessage());
                String combined = detail == null ? e.getMessage() : detail + "; " + e.getMessage();
                return response(id, Status.ERROR, decision, target, localModel.modelName(), Reason.FEHLER,
                        combined, null, new Timings(decisionMs, millisSince(answerStart), millisSince(start)));
            }
        }
        long answerMs = millisSince(answerStart);
        LOG.infof("answered id=%s target=%s answerMs=%d answerLength=%d", id, target, answerMs, answer.length());
        return response(id, Status.ANSWERED, decision, target, modelFor(target), reason, detail, answer,
                new Timings(decisionMs, answerMs, millisSince(start)));
    }

    private String modelFor(Target target) {
        return target.isCloud() ? cloudModel.modelName() : localModel.modelName();
    }

    private static RouteResponse response(String id, Status status, PrivacyDecision d, Target target,
                                          String model, Reason reason, String detail, String answer,
                                          Timings timings) {
        Reasons reasons = new Reasons(
                reason,
                detail,
                d == null ? null : d.probability(PrivacyLevel.D0),
                d == null ? null : d.confidence(),
                d == null ? null : d.piiTypes(),
                d == null ? null : d.probabilities());
        return new RouteResponse(id, status, d == null ? null : d.level(), target, model, reasons, answer, timings);
    }

    private static long millisSince(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }
}
