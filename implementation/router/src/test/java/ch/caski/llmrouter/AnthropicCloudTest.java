package ch.caski.llmrouter;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;

/** Cloud-Modell über die Claude API (provider=anthropic), mit WireMock statt api.anthropic.com. */
@QuarkusTest
@TestProfile(AnthropicCloudTest.AnthropicProfile.class)
class AnthropicCloudTest {

    public static class AnthropicProfile implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of(
                    "router.cloud.provider", "anthropic",
                    "router.cloud.base-url", "${wiremock.url}/anthropic",
                    "router.cloud.model", "claude-sonnet-5",
                    "router.cloud.api-key", "sk-test");
        }
    }

    private static final String DECISION = "/decision/v1/systemone";
    private static final String LOCAL = "/local/api/chat";
    private static final String CLAUDE = "/anthropic/v1/messages";

    private WireMockServer wm;

    @BeforeEach
    void reset() {
        wm = WireMockModels.server;
        wm.resetAll();
        wm.stubFor(post(urlEqualTo(LOCAL)).willReturn(json(
                "{\"model\":\"gemma3:4b\",\"message\":{\"role\":\"assistant\",\"content\":\"Antwort lokal\"},\"done\":true}")));
    }

    @Test
    void sicheresD0GehtAnClaude() {
        stubD0();
        stubClaude("end_turn", "Antwort Claude");

        route().statusCode(200)
                .body("target", equalTo("CLOUD"))
                .body("model", equalTo("claude-sonnet-5"))
                .body("answer", equalTo("Antwort Claude"));

        wm.verify(1, postRequestedFor(urlEqualTo(CLAUDE))
                .withHeader("Authorization", WireMock.equalTo("Bearer sk-test"))
                .withRequestBody(matchingJsonPath("$.model", WireMock.equalTo("claude-sonnet-5")))
                .withRequestBody(matchingJsonPath("$.messages[0].role", WireMock.equalTo("user"))));
        wm.verify(0, postRequestedFor(urlEqualTo(LOCAL)));
    }

    @Test
    void claudeFehlerFaelltAufLokalZurueck() {
        stubD0();
        wm.stubFor(post(urlEqualTo(CLAUDE)).willReturn(aResponse().withStatus(400)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"type\":\"error\",\"error\":{\"type\":\"invalid_request_error\",\"message\":\"kaputt\"}}")));

        route().statusCode(200)
                .body("target", equalTo("LOCAL_COMPLEX"))
                .body("reasons.reason", equalTo("FEHLER"))
                .body("reasons.detail", containsString("HTTP 400"))
                .body("answer", equalTo("Antwort lokal"));
    }

    @Test
    void refusalFaelltAufLokalZurueck() {
        stubD0();
        stubClaude("refusal", "");

        route().statusCode(200)
                .body("target", equalTo("LOCAL_COMPLEX"))
                .body("reasons.detail", containsString("refusal"))
                .body("answer", equalTo("Antwort lokal"));
    }

    @Test
    void d1GehtNieAnClaude() {
        wm.stubFor(post(urlEqualTo(DECISION)).willReturn(json(systemOne("D1", 0.02, 0.96))));
        route().statusCode(200).body("target", equalTo("LOCAL_COMPLEX"));
        wm.verify(0, postRequestedFor(urlEqualTo(CLAUDE)));
    }

    private ValidatableResponse route() {
        return given().header("X-API-Key", "test-key").contentType(ContentType.JSON)
                .body(Map.of("prompt", "Erkläre TCP")).post("/route").then();
    }

    private void stubD0() {
        wm.stubFor(post(urlEqualTo(DECISION)).willReturn(json(systemOne("D0", 0.98, 0.01))));
    }

    private void stubClaude(String stopReason, String text) {
        String content = text.isEmpty() ? "[]" : "[{\"type\":\"text\",\"text\":\"" + text + "\"}]";
        wm.stubFor(post(urlEqualTo(CLAUDE)).willReturn(json(
                "{\"id\":\"msg_1\",\"type\":\"message\",\"role\":\"assistant\",\"model\":\"claude-sonnet-5\","
                        + "\"content\":" + content + ",\"stop_reason\":\"" + stopReason + "\","
                        + "\"stop_sequence\":null,\"usage\":{\"input_tokens\":10,\"output_tokens\":5}}")));
    }

    private static String systemOne(String level, double d0, double d1) {
        double rest = (1.0 - d0 - d1) / 2;
        return "{\"model\":\"kev\",\"answers\":{\"privacy_level\":{\"type\":\"choice\",\"choice\":\"" + level
                + "\",\"probabilities\":{\"D0\":" + d0 + ",\"D1\":" + d1 + ",\"D2\":" + rest + ",\"D3\":" + rest
                + "},\"confidence\":0.9}}}";
    }

    private static com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder json(String body) {
        return aResponse().withStatus(200).withHeader("Content-Type", "application/json").withBody(body);
    }
}
