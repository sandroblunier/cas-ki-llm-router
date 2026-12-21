package ch.caski.llmrouter.routing;

/** Die Ausgabe des Entscheidungsmodells ist nicht gültig. */
public class InvalidDecisionException extends RuntimeException {
    public InvalidDecisionException(String message) {
        super(message);
    }
}
