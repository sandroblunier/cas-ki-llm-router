package ch.caski.llmrouter.model;

import ch.caski.llmrouter.config.RouterConfig.ModelEndpoint;
import io.quarkus.rest.client.reactive.QuarkusRestClientBuilder;
import jakarta.ws.rs.client.ClientRequestFilter;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Schlanker Modelladapter für eine Ollama-kompatible Chat-API. Eine Instanz pro
 * konfiguriertem Modell (Entscheidungs-, lokales und Cloud-Modell).
 *
 * Bewusst ohne LLM-Framework: Der Router kontrolliert jeden Aufruf selbst
 * (Stack-Entscheid, siehe docs/stack-entscheid.md).
 */
public class OllamaChatClient {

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

    public String modelName() {
        return endpoint.model();
    }

    /** Einfache Anfrage ohne Verlauf (Grundsatz 6: kein Verlauf). */
    public String chat(String userPrompt) {
        return chat(List.of(new OllamaDtos.Message("user", userPrompt)), null, null);
    }

    /**
     * Allgemeiner Aufruf. {@code format} kann "json" oder ein JSON-Schema sein
     * (strukturierte Ausgabe von Ollama).
     */
    public String chat(List<OllamaDtos.Message> messages, Object format, Map<String, Object> options) {
        OllamaDtos.ChatRequest request = new OllamaDtos.ChatRequest(
                endpoint.model(), messages, false, format, options);
        OllamaDtos.ChatResponse response;
        try {
            response = api.chat(request);
        } catch (WebApplicationException e) {
            throw new ModelCallException(name + " lehnt die Anfrage ab: HTTP "
                    + e.getResponse().getStatus() + errorBody(e.getResponse()), e);
        } catch (RuntimeException e) {
            throw new ModelCallException(name + " nicht verfügbar: " + rootMessage(e), e);
        }
        if (response == null || response.message() == null
                || response.message().content() == null || response.message().content().isBlank()) {
            throw new ModelCallException(name + " lieferte eine leere Antwort");
        }
        return response.message().content();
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
