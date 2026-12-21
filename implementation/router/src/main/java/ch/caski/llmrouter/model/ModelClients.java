package ch.caski.llmrouter.model;

import ch.caski.llmrouter.config.RouterConfig;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import jakarta.inject.Named;

/** Erzeugt die drei Modelladapter aus der Konfiguration. */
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
    OllamaChatClient local(RouterConfig config) {
        return new OllamaChatClient("Lokales Modell", config.local());
    }

    @Produces
    @Singleton
    @Named("cloud")
    OllamaChatClient cloud(RouterConfig config) {
        return new OllamaChatClient("Cloud-Modell", config.cloud());
    }
}
