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
        return Map.ofEntries(
                Map.entry("wiremock.url", base),
                Map.entry("router.decision.base-url", base + "/decision"),
                Map.entry("router.decision.model", "kev"),
                Map.entry("router.decision.timeout", "1s"),
                Map.entry("router.local.base-url", base + "/local"),
                Map.entry("router.local.model", "gemma3:4b"),
                Map.entry("router.cloud.base-url", base + "/cloud"),
                Map.entry("router.cloud.model", "gemma4:31b"),
                Map.entry("router.cloud.api-key", "cloud-secret"),
                Map.entry("router.cloud.timeout", "2s"));
    }

    @Override
    public void stop() {
        if (server != null) {
            server.stop();
        }
    }
}
