package ch.caski.llmrouter.model;

/**
 * Ein Antwortmodell (lokal oder Cloud). Jede Anfrage wird ohne Verlauf übergeben
 * (Grundsatz 6). Fehler werden als {@link ModelCallException} gemeldet.
 */
public interface AnswerModel {

    String modelName();

    String answer(String prompt);
}
