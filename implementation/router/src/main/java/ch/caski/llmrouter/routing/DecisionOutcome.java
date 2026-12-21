package ch.caski.llmrouter.routing;

/**
 * Ergebnis eines Entscheids: entweder ein gültiger Entscheid oder ein Fehler
 * (nicht erreichbar, Timeout, ungültige Ausgabe). Fehler führen immer zu lokal.
 */
public sealed interface DecisionOutcome {

    record Success(PrivacyDecision decision) implements DecisionOutcome {
    }

    record Failure(String detail) implements DecisionOutcome {
    }
}
