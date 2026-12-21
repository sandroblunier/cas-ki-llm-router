package ch.caski.llmrouter;

import com.github.tomakehurst.wiremock.WireMockServer;
import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;

import java.util.Map;

import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;

/**
 * Startet einen WireMock-Server, der alle drei Modelle simuliert:
 * /decision/api/chat, /local/api/chat und /cloud/api/chat.
 */
public class WireMockModels implements QuarkusTestResourceLifecycleManager {

    static WireMockServer server;

    @Override
    public Map<String, String> start() {
        server = new WireMockServer(wireMockConfig().dynamicPort());
        server.start();
        String base = server.baseUrl();
        return Map.of(
                "router.decision.base-url", base + "/decision",
                "router.decision.model", "kev",
                "router.decision.timeout", "1s",
                "router.local.base-url", base + "/local",
                "router.local.model", "gemma3:4b",
                "router.cloud.base-url", base + "/cloud",
                "router.cloud.model", "gemma4:31b",
                "router.cloud.api-key", "cloud-secret",
                "router.cloud.timeout", "2s");
    }

    @Override
    public void stop() {
        if (server != null) {
            server.stop();
        }
    }
}
