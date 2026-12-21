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

@Path("/route")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class RouteResource {

    @Inject
    RouterService router;

    @POST
    public Response route(RouteRequest request) {
        if (request == null || request.prompt() == null || request.prompt().isBlank()) {
            throw new BadRequestException("prompt fehlt");
        }
        RouteResponse response = router.route(request.prompt(), request.dryRun());
        int status = response.status() == RouteResponse.Status.ERROR ? 503 : 200;
        return Response.status(status).entity(response).build();
    }
}
