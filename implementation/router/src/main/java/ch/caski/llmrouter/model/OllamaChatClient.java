package ch.caski.llmrouter.model;

import ch.caski.llmrouter.config.RouterConfig.ModelEndpoint;
import io.quarkus.rest.client.reactive.QuarkusRestClientBuilder;
import jakarta.ws.rs.client.ClientRequestFilter;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Schlanker Modelladapter für die Ollama-API (Chat und System One). Eine Instanz pro
 * konfiguriertem Modell (Entscheidungs-, lokales und Cloud-Modell).
 *
 * Bewusst ohne LLM-Framework: Der Router kontrolliert jeden Aufruf selbst
 * (Stack-Entscheid, siehe docs/stack-entscheid.md).
 */
public class OllamaChatClient implements AnswerModel {

    private final String name;
    private final ModelEndpoint endpoint;
    private final OllamaApi api;

    public OllamaChatClient(String name, ModelEndpoint endpoint) {
        this.name = name;
        this.endpoint = endpoint;
        QuarkusRestClientBuilder builder = QuarkusRestClientBuilder.newBuilder()
                .baseUri(endpoint.baseUrl())
                .connectTimeout(endpoint.connectTimeout().toMillis(), TimeUnit.MILLISECONDS)
                .readTimeout(endpoint.timeout().toMillis(), TimeUnit.MILLISECONDS);
        endpoint.apiKey().filter(k -> !k.isBlank()).ifPresent(key ->
                builder.register((ClientRequestFilter) ctx ->
                        ctx.getHeaders().putSingle(HttpHeaders.AUTHORIZATION, "Bearer " + key)));
        this.api = builder.build(OllamaApi.class);
    }

    @Override
    public String answer(String prompt) {
        return chat(prompt);
    }

    @Override
    public String modelName() {
        return endpoint.model();
    }

    /** Einfache Anfrage ohne Verlauf (Grundsatz 6: kein Verlauf). */
    public String chat(String userPrompt) {
        OllamaDtos.ChatRequest request = new OllamaDtos.ChatRequest(
                endpoint.model(), List.of(new OllamaDtos.Message("user", userPrompt)), false, null, null);
        OllamaDtos.ChatResponse response = call(() -> api.chat(request));
        if (response == null || response.message() == null
                || response.message().content() == null || response.message().content().isBlank()) {
            throw new ModelCallException(name + " lieferte eine leere Antwort");
        }
        return response.message().content();
    }

    /**
     * Aufruf eines System-One-Entscheidungsmodells (POST /v1/systemone).
     *
     * @param state     der zu beurteilende Text
     * @param questions Fragen, nach Name geordnet (choice, noul oder score)
     * @return das Objekt {@code answers} der Antwort
     */
    public JsonNode systemOne(String state, Map<String, Object> questions) {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("model", endpoint.model());
        request.put("state", state);
        request.put("questions", questions);
        JsonNode response = call(() -> api.systemOne(request));
        if (response == null || !response.path("answers").isObject()) {
            throw new ModelCallException(name + " lieferte keine Antworten (answers fehlt)");
        }
        return response.get("answers");
    }

    private <T> T call(Supplier<T> call) {
        try {
            return call.get();
        } catch (WebApplicationException e) {
            throw new ModelCallException(name + " lehnt die Anfrage ab: HTTP "
                    + e.getResponse().getStatus() + errorBody(e.getResponse()), e);
        } catch (RuntimeException e) {
            throw new ModelCallException(name + " nicht verfügbar: " + rootMessage(e), e);
        }
    }

    /** Fehlermeldung von Ollama ({"error":"..."}), gekürzt; enthält keinen Anfragetext. */
    private static String errorBody(Response response) {
        try {
            String body = response.readEntity(String.class);
            if (body == null || body.isBlank()) {
                return "";
            }
            body = body.strip().replaceAll("\\s+", " ");
            return " " + (body.length() > 300 ? body.substring(0, 300) + "…" : body);
        } catch (RuntimeException ignored) {
            return "";
        }
    }

    private static String rootMessage(Throwable t) {
        Throwable root = t;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String msg = root.getMessage();
        return root.getClass().getSimpleName() + (msg == null ? "" : ": " + msg);
    }
}
