package ch.caski.llmrouter.routing;

import ch.caski.llmrouter.config.RouterConfig;
import ch.caski.llmrouter.model.ModelCallException;
import ch.caski.llmrouter.model.OllamaChatClient;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.jboss.logging.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Map;

/**
 * Entscheid 1: fragt das Entscheidungsmodell (System One, z. B. kev) mit genau
 * einer choice-Frage nach der Datenschutzstufe D0–D3 (Design v2, Abschnitt 5.4).
 * Die Wahrscheinlichkeiten je Stufe liefert das Modell direkt.
 *
 * Die Frage steht in {@code prompts/privacy-decision.question.json}.
 */
@ApplicationScoped
public class PrivacyClassifier {

    /** Name der Frage im System-One-Aufruf. */
    public static final String QUESTION = "privacy_level";

    private static final Logger LOG = Logger.getLogger(PrivacyClassifier.class);

    private final OllamaChatClient decisionModel;
    private final PrivacyDecisionParser parser;
    private final Map<String, Object> questions;

    @Inject
    public PrivacyClassifier(@Named("decision") OllamaChatClient decisionModel,
                             ObjectMapper mapper,
                             RouterConfig config) {
        this.decisionModel = decisionModel;
        this.parser = new PrivacyDecisionParser(config.privacy().probabilitySumTolerance());
        this.questions = Map.of(QUESTION, loadQuestion(mapper));
    }

    public String modelName() {
        return decisionModel.modelName();
    }

    public DecisionOutcome classify(String prompt) {
        try {
            JsonNode answers = decisionModel.systemOne(prompt, questions);
            return new DecisionOutcome.Success(parser.parse(answers.get(QUESTION)));
        } catch (ModelCallException e) {
            LOG.warnf("Entscheid 1 fehlgeschlagen: %s", e.getMessage());
            return new DecisionOutcome.Failure(e.getMessage());
        } catch (InvalidDecisionException e) {
            LOG.warnf("Entscheid 1 ungültige Ausgabe: %s", e.getMessage());
            return new DecisionOutcome.Failure("Ungültige Ausgabe des Entscheidungsmodells: " + e.getMessage());
        } catch (RuntimeException e) {
            LOG.error("Unerwarteter Fehler in Entscheid 1", e);
            return new DecisionOutcome.Failure("Unerwarteter Fehler in Entscheid 1: " + e.getClass().getSimpleName());
        }
    }

    private static Map<String, Object> loadQuestion(ObjectMapper mapper) {
        String path = "prompts/privacy-decision.question.json";
        try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Ressource fehlt: " + path);
            }
            return mapper.readValue(in, new TypeReference<Map<String, Object>>() {
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
