package ch.caski.llmrouter.model;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.Map;

/**
 * Minimale Abbildung der Ollama-API:
 * <ul>
 *   <li>POST /api/chat für die Antwortmodelle (lokal und Ollama Cloud), ohne Streaming</li>
 *   <li>POST /v1/systemone für Entscheidungsmodelle wie kev (typisierte Fragen,
 *       Wahrscheinlichkeiten je Option)</li>
 * </ul>
 */
@Path("/")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public interface OllamaApi {

    @POST
    @Path("api/chat")
    OllamaDtos.ChatResponse chat(OllamaDtos.ChatRequest request);

    @POST
    @Path("v1/systemone")
    JsonNode systemOne(Map<String, Object> request);
}
