package ch.caski.llmrouter.routing;

/**
 * Zielrouten. In Schritt 1 wird lokal immer LOCAL_COMPLEX verwendet, weil
 * Entscheid 2 (Komplexität) noch fehlt (Design v2, Abschnitt 5.4).
 * LOCAL_SIMPLE und LOCAL_MEDIUM folgen in Schritt 3.
 */
public enum Target {
    LOCAL_SIMPLE,
    LOCAL_MEDIUM,
    LOCAL_COMPLEX,
    CLOUD;

    public boolean isCloud() {
        return this == CLOUD;
    }
}
