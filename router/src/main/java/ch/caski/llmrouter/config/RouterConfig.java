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

    interface ModelEndpoint {
        /** Basis-URL einer Ollama-kompatiblen API, z. B. http://localhost:11434. */
        URI baseUrl();

        /** Modellname, z. B. gemma3:4b. */
        String model();

        /** Maximale Dauer eines Aufrufs (Lesen der Antwort). */
        Duration timeout();

        @WithDefault("5s")
        Duration connectTimeout();

        /** Optionaler API-Schlüssel, wird als Bearer-Token gesendet (z. B. Ollama Cloud). */
        Optional<String> apiKey();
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
