package ch.caski.llmrouter.routing;

/** Ergebnis der Routing-Policy. */
public record RouteDecision(Target target, Reason reason, String detail) {
}
