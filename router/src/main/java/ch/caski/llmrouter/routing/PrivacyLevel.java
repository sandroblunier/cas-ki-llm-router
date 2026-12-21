package ch.caski.llmrouter.routing;

/** Datenschutzstufen gemäss Design v2, Abschnitt 6. Nur D0 darf in die Cloud. */
public enum PrivacyLevel {
    /** Unkritischer Inhalt ohne Personendaten oder vertrauliche Informationen. */
    D0,
    /** Personenbezogene Daten. */
    D1,
    /** Besonders schützenswerte Personendaten. */
    D2,
    /** Vertrauliche Geschäftsinformationen ohne Personenbezug. */
    D3
}
