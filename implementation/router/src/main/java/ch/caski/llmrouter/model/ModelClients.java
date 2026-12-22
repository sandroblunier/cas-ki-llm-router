package ch.caski.llmrouter.model;

import ch.caski.llmrouter.config.RouterConfig;
import ch.caski.llmrouter.config.RouterConfig.ModelEndpoint;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Named;
import jakarta.inject.Singleton;

/** Erzeugt die Modelladapter aus der Konfiguration. */
@ApplicationScoped
public class ModelClients {

    @Produces
    @Singleton
    @Named("decision")
    OllamaChatClient decision(RouterConfig config) {
        return new OllamaChatClient("Entscheidungsmodell", config.decision());
    }

    @Produces
    @Singleton
    @Named("local")
    AnswerModel local(RouterConfig config) {
        return answerModel("Lokales Modell", config.local());
    }

    @Produces
    @Singleton
    @Named("cloud")
    AnswerModel cloud(RouterConfig config) {
        return answerModel("Cloud-Modell", config.cloud());
    }

    private static AnswerModel answerModel(String name, ModelEndpoint endpoint) {
        return switch (endpoint.provider()) {
            case OLLAMA -> new OllamaChatClient(name, endpoint);
            case ANTHROPIC -> new AnthropicAnswerModel(name, endpoint);
        };
    }
}
