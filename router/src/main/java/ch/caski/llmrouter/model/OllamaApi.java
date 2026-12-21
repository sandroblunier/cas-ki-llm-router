package ch.caski.llmrouter.model;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

/**
 * Minimale Abbildung der Ollama-Chat-API (POST /api/chat, ohne Streaming).
 * Dieselbe API wird für lokale Modelle und für Ollama Cloud (https://ollama.com) verwendet.
 */
@Path("/api")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public interface OllamaApi {

    @POST
    @Path("/chat")
    OllamaDtos.ChatResponse chat(OllamaDtos.ChatRequest request);
}
