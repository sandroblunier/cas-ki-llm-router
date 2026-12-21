package ch.caski.llmrouter.api;

import ch.caski.llmrouter.routing.RouterService;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/route")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "Routing")
@SecurityRequirement(name = "apiKey")
public class RouteResource {

    @Inject
    RouterService router;

    @POST
    @Operation(summary = "Anfrage beurteilen und an das Zielmodell weiterleiten",
            description = "Entscheid 1 bestimmt die Datenschutzstufe D0-D3. Sicheres D0 geht in die Cloud, "
                    + "alles andere lokal. Mit dryRun=true wird nur klassifiziert.")
    @APIResponse(responseCode = "200", description = "Beantwortet oder Dry Run",
            content = @Content(schema = @Schema(implementation = RouteResponse.class)))
    @APIResponse(responseCode = "400", description = "prompt fehlt")
    @APIResponse(responseCode = "401", description = "X-API-Key fehlt oder ist ungültig")
    @APIResponse(responseCode = "503", description = "Lokales Modell nicht verfügbar (Status ERROR, keine Cloud)",
            content = @Content(schema = @Schema(implementation = RouteResponse.class)))
    public Response route(RouteRequest request) {
        if (request == null || request.prompt() == null || request.prompt().isBlank()) {
            throw new BadRequestException("prompt fehlt");
        }
        RouteResponse response = router.route(request.prompt(), request.dryRun());
        int status = response.status() == RouteResponse.Status.ERROR ? 503 : 200;
        return Response.status(status).entity(response).build();
    }
}
