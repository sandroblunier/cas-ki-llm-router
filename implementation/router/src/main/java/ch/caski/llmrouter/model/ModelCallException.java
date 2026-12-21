package ch.caski.llmrouter.model;

/** Fehler beim Aufruf eines Modells: nicht erreichbar, Timeout, HTTP-Fehler oder leere Antwort. */
public class ModelCallException extends RuntimeException {

    public ModelCallException(String message, Throwable cause) {
        super(message, cause);
    }

    public ModelCallException(String message) {
        super(message);
    }
}
