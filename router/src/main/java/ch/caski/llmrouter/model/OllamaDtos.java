package ch.caski.llmrouter.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.Map;

/** Datenobjekte der Ollama-Chat-API. Nur die benötigten Felder. */
public final class OllamaDtos {

    private OllamaDtos() {
    }

    public record Message(String role, String content) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ChatRequest(String model,
                              List<Message> messages,
                              boolean stream,
                              Object format,
                              Map<String, Object> options) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ChatResponse(String model, Message message, Boolean done) {
    }
}
