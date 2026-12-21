package ch.caski.llmrouter.security;

import ch.caski.llmrouter.config.RouterConfig;
import jakarta.inject.Inject;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.server.ServerRequestFilter;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

/**
 * Verlangt den Header X-API-Key für alle REST-Endpunkte (Design v2, Abschnitt 11.1).
 * /q/health läuft ausserhalb von Quarkus REST und bleibt ohne Schlüssel erreichbar.
 */
public class ApiKeyFilter {

    public static final String HEADER = "X-API-Key";

    private final List<byte[]> validKeys;

    @Inject
    public ApiKeyFilter(RouterConfig config) {
        this.validKeys = config.security().apiKeys().stream()
                .map(String::strip)
                .filter(k -> !k.isEmpty())
                .map(k -> k.getBytes(StandardCharsets.UTF_8))
                .toList();
    }

    @ServerRequestFilter(preMatching = true)
    public Response check(ContainerRequestContext ctx) {
        String key = ctx.getHeaderString(HEADER);
        if (key != null && isValid(key.getBytes(StandardCharsets.UTF_8))) {
            return null;
        }
        return Response.status(Response.Status.UNAUTHORIZED)
                .type(MediaType.APPLICATION_JSON_TYPE.withCharset("UTF-8"))
                .entity("{\"error\":\"X-API-Key fehlt oder ist ungültig\"}")
                .build();
    }

    private boolean isValid(byte[] candidate) {
        boolean ok = false;
        for (byte[] valid : validKeys) {
            ok |= MessageDigest.isEqual(valid, candidate);
        }
        return ok;
    }
}
