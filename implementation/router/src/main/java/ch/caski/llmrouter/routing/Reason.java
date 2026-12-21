package ch.caski.llmrouter.routing;

/**
 * Begründungscodes von Schritt 1. D0_CLOUD ist eine Übergangsregel und wird in
 * Schritt 3 durch EINFACH_MITTEL, KOMPLEX und KOMPLEX_UNSICHER ersetzt.
 */
public enum Reason {
    /** Fehler, Timeout oder ungültige Ausgabe (Regel 2) bzw. Cloud-Fehler. */
    FEHLER,
    /** Datenschutzstufe D1, D2 oder D3 (Regel 3). */
    STUFE,
    /** D0, aber Konfidenz unter der Schwelle (Regel 4). */
    ZWEIFEL,
    /** Sicheres D0, vereinfachte Regel von Schritt 1: Cloud. */
    D0_CLOUD
}
