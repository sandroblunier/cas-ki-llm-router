package ch.caski.llmrouter.routing;

import ch.caski.llmrouter.config.RouterConfig;
import ch.caski.llmrouter.model.ModelCallException;
import ch.caski.llmrouter.model.OllamaChatClient;
import ch.caski.llmrouter.model.OllamaDtos.Message;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.jboss.logging.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Entscheid 1: fragt das Entscheidungsmodell ausschliesslich nach der
 * Datenschutzstufe D0–D3 (Design v2, Abschnitt 5.4). Strukturierte Ausgabe über
 * das format-Feld von Ollama mit JSON-Schema, Temperatur 0.
 */
@ApplicationScoped
public class PrivacyClassifier {

    private static final Logger LOG = Logger.getLogger(PrivacyClassifier.class);

    private final OllamaChatClient decisionModel;
    private final PrivacyDecisionParser parser;
    private final String systemPrompt;
    private final JsonNode schema;

    @Inject
    public PrivacyClassifier(@Named("decision") OllamaChatClient decisionModel,
                             ObjectMapper mapper,
                             RouterConfig config) {
        this.decisionModel = decisionModel;
        this.parser = new PrivacyDecisionParser(mapper, config.privacy().probabilitySumTolerance());
        this.systemPrompt = resource("prompts/privacy-decision.txt");
        try {
            this.schema = mapper.readTree(resource("prompts/privacy-decision.schema.json"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public String modelName() {
        return decisionModel.modelName();
    }

    public DecisionOutcome classify(String prompt) {
        try {
            String raw = decisionModel.chat(
                    List.of(new Message("system", systemPrompt), new Message("user", prompt)),
                    schema,
                    Map.of("temperature", 0));
            return new DecisionOutcome.Success(parser.parse(raw));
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

    private static String resource(String path) {
        try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Ressource fehlt: " + path);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
