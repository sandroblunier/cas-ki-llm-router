package ch.caski.llmrouter.config;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Gesamte Router-Konfiguration. Wird beim Start geladen; Änderungen zur Laufzeit
 * sind nicht vorgesehen (Design v2, Abschnitt 9).
 */
@ConfigMapping(prefix = "router")
public interface RouterConfig {

    /** Entscheidungsmodell (Entscheid 1: Datenschutzstufe). */
    ModelEndpoint decision();

    /** Lokales Antwortmodell (Ziele LOCAL_SIMPLE, LOCAL_MEDIUM, LOCAL_COMPLEX). */
    ModelEndpoint local();

    /** Cloud-Antwortmodell. */
    ModelEndpoint cloud();

    Privacy privacy();

    Security security();

    /** Schnittstelle eines Antwortmodells. */
    enum Provider {
        /** Ollama-API (/api/chat), lokal oder Ollama Cloud. */
        OLLAMA,
        /** Claude API von Anthropic (Messages API, offizielles Java-SDK). */
        ANTHROPIC
    }

    interface ModelEndpoint {
        /** Schnittstelle; für das Entscheidungsmodell immer Ollama. */
        @WithDefault("ollama")
        Provider provider();

        /** Basis-URL einer Ollama-kompatiblen API, z. B. http://localhost:11434. */
        URI baseUrl();

        /** Modellname, z. B. gemma3:4b. */
        String model();

        /** Maximale Dauer eines Aufrufs (Lesen der Antwort). */
        Duration timeout();

        @WithDefault("5s")
        Duration connectTimeout();

        /** Optionaler API-Schlüssel (Ollama Cloud: Bearer-Token; Anthropic: vom SDK gesetzt). */
        Optional<String> apiKey();

        /** Maximale Antwortlänge in Token (nur Anthropic). */
        @WithDefault("16000")
        long maxTokens();
    }

    interface Privacy {
        /** Mindestwahrscheinlichkeit für D0, damit eine Anfrage in die Cloud darf. */
        @WithDefault("0.95")
        double threshold();

        /** Erlaubte Abweichung der Summe der Wahrscheinlichkeiten von 1.0. */
        @WithDefault("0.05")
        double probabilitySumTolerance();
    }

    interface Security {
        /** Gültige Werte für den Header X-API-Key. */
        List<String> apiKeys();
    }
}
