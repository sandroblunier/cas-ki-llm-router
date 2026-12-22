package ch.caski.llmrouter.model;

import ch.caski.llmrouter.config.RouterConfig.ModelEndpoint;
import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.StopReason;

import java.util.stream.Collectors;

/**
 * Cloud-Antwortmodell über die Claude API (Messages API) mit dem offiziellen
 * Anthropic-Java-SDK. Wird nur nach positiver Freigabe durch die Routing-Policy
 * aufgerufen; jeder Fehler führt im Router auf das lokale Modell zurück.
 */
public class AnthropicAnswerModel implements AnswerModel {

    private final String name;
    private final ModelEndpoint endpoint;
    private final AnthropicClient client;

    public AnthropicAnswerModel(String name, ModelEndpoint endpoint) {
        this.name = name;
        this.endpoint = endpoint;
        AnthropicOkHttpClient.Builder builder = AnthropicOkHttpClient.builder()
                .baseUrl(endpoint.baseUrl().toString())
                .timeout(endpoint.timeout())
                // Bei Fehlern lieber rasch lokal antworten als lange wiederholen
                .maxRetries(1);
        String key = endpoint.apiKey().filter(k -> !k.isBlank())
                .orElseThrow(() -> new IllegalStateException(
                        "router.cloud.api-key fehlt (CLOUD_API_KEY in .env setzen)"));
        this.client = builder.apiKey(key).build();
    }

    @Override
    public String modelName() {
        return endpoint.model();
    }

    @Override
    public String answer(String prompt) {
        MessageCreateParams params = MessageCreateParams.builder()
                .model(endpoint.model())
                .maxTokens(endpoint.maxTokens())
                .addUserMessage(prompt)
                .build();
        Message message;
        try {
            message = client.messages().create(params);
        } catch (RateLimitException e) {
            throw new ModelCallException(name + ": Rate-Limit erreicht (HTTP 429)", e);
        } catch (AnthropicServiceException e) {
            throw new ModelCallException(name + " lehnt die Anfrage ab: HTTP " + e.statusCode()
                    + " " + e.getMessage(), e);
        } catch (AnthropicIoException e) {
            throw new ModelCallException(name + " nicht verfügbar: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            throw new ModelCallException(name + " nicht verfügbar: " + e.getClass().getSimpleName(), e);
        }

        if (message.stopReason().filter(r -> r.equals(StopReason.REFUSAL)).isPresent()) {
            throw new ModelCallException(name + " hat die Anfrage abgelehnt (stop_reason refusal)");
        }
        String text = message.content().stream()
                .flatMap(block -> block.text().stream())
                .map(t -> t.text())
                .collect(Collectors.joining());
        if (text.isBlank()) {
            throw new ModelCallException(name + " lieferte eine leere Antwort");
        }
        return text;
    }
}
