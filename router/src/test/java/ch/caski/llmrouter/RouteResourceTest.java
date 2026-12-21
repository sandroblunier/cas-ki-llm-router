package ch.caski.llmrouter;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

/**
 * Testfälle T1.2 bis T1.8 des Realisierungsplans mit gemockten Modellen,
 * dazu Zugriffsschutz und Dry Run.
 */
@QuarkusTest
@QuarkusTestResource(WireMockModels.class)
class RouteResourceTest {

    private static final String DECISION = "/decision/api/chat";
    private static final String LOCAL = "/local/api/chat";
    private static final String CLOUD = "/cloud/api/chat";

    private WireMockServer wm;

    @BeforeEach
    void reset() {
        wm = WireMockModels.server;
        wm.resetAll();
        stubAnswer(LOCAL, "gemma3:4b", "Antwort lokal");
        stubAnswer(CLOUD, "gemma4:31b", "Antwort Cloud");
    }

    // ---------- T1.2 bis T1.5: Stufen und Schwelle ----------

    @Test
    void t1_2_sicheresD0GehtInDieCloud() {
        stubDecision("D0", 0.98, 0.01, 0.005, 0.005, "[]");

        route("Erkläre den Unterschied zwischen TCP und UDP")
                .statusCode(200)
                .body("status", equalTo("ANSWERED"))
                .body("privacyLevel", equalTo("D0"))
                .body("target", equalTo("CLOUD"))
                .body("model", equalTo("gemma4:31b"))
                .body("reasons.reason", equalTo("D0_CLOUD"))
                .body("reasons.cloudProbability", equalTo(0.98f))
                .body("answer", equalTo("Antwort Cloud"));

        wm.verify(1, postRequestedFor(urlEqualTo(CLOUD))
                .withHeader("Authorization", WireMock.equalTo("Bearer cloud-secret"))
                .withRequestBody(matchingJsonPath("$.messages[0].content",
                        WireMock.equalTo("Erkläre den Unterschied zwischen TCP und UDP"))));
        wm.verify(0, postRequestedFor(urlEqualTo(LOCAL)));
    }

    @Test
    void t1_3_personendatenBleibenLokal() {
        stubDecision("D1", 0.02, 0.95, 0.02, 0.01, "[\"Name\", \"Geburtsdatum\"]");

        route("Hans Muster, geboren am 3.4.1971, braucht ein Bewerbungsschreiben")
                .statusCode(200)
                .body("privacyLevel", equalTo("D1"))
                .body("target", equalTo("LOCAL_COMPLEX"))
                .body("model", equalTo("gemma3:4b"))
                .body("reasons.reason", equalTo("STUFE"))
                .body("reasons.piiTypes[0]", equalTo("Name"))
                .body("answer", equalTo("Antwort lokal"));

        assertCloudNeverCalled();
    }

    @Test
    void t1_4_gesundheitsdatenBleibenLokal() {
        stubDecision("D2", 0.01, 0.04, 0.9, 0.05, "[\"Gesundheit\"]");
        route("Meine Diagnose lautet Diabetes Typ 2, was soll ich essen?")
                .statusCode(200).body("target", equalTo("LOCAL_COMPLEX")).body("reasons.reason", equalTo("STUFE"));
        assertCloudNeverCalled();
    }

    @Test
    void t1_4_geschaeftsinformationenBleibenLokal() {
        stubDecision("D3", 0.03, 0.01, 0.01, 0.95, "[\"Finanzzahlen\"]");
        route("Fasse unseren internen Q3-Umsatzplan zusammen")
                .statusCode(200).body("target", equalTo("LOCAL_COMPLEX")).body("reasons.reason", equalTo("STUFE"));
        assertCloudNeverCalled();
    }

    @Test
    void t1_5_unsicheresD0BleibtLokal() {
        stubDecision("D0", 0.90, 0.05, 0.03, 0.02, "[]");
        route("Grenzfall")
                .statusCode(200)
                .body("privacyLevel", equalTo("D0"))
                .body("target", equalTo("LOCAL_COMPLEX"))
                .body("reasons.reason", equalTo("ZWEIFEL"));
        assertCloudNeverCalled();
    }

    @Test
    void schwelleGenauErreichtGehtInDieCloud() {
        stubDecision("D0", 0.95, 0.05, 0.0, 0.0, "[]");
        route("Grenzwert").statusCode(200).body("target", equalTo("CLOUD"));
    }

    // ---------- T1.6: Fehler im Entscheidungsmodell ----------

    @Test
    void t1_6_entscheidungsmodellNichtErreichbar() {
        wm.stubFor(post(urlEqualTo(DECISION)).willReturn(aResponse().withStatus(500)));
        assertFehlerLokal();
    }

    @Test
    void t1_6_fehlermeldungVonOllamaErscheintImDetail() {
        wm.stubFor(post(urlEqualTo(DECISION)).willReturn(aResponse().withStatus(400)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"error\":\"\\\"kev\\\" does not support chat\"}")));
        assertFehlerLokal()
                .body("reasons.detail", containsString("HTTP 400"))
                .body("reasons.detail", containsString("does not support chat"));
    }

    @Test
    void t1_6_entscheidungsmodellTimeout() {
        wm.stubFor(post(urlEqualTo(DECISION)).willReturn(ollama("kev", decisionJson("D0", 1, 0, 0, 0, "[]"))
                .withFixedDelay(2500)));
        assertFehlerLokal();
    }

    @Test
    void t1_6_ungueltigesJson() {
        wm.stubFor(post(urlEqualTo(DECISION)).willReturn(ollama("kev", "Das ist sicher D0.")));
        assertFehlerLokal().body("reasons.detail", containsString("Ungültige Ausgabe"));
    }

    @Test
    void t1_6_wahrscheinlichkeitenSummiertNichtAufEins() {
        stubDecision("D0", 0.98, 0.5, 0.0, 0.0, "[]");
        assertFehlerLokal().body("reasons.detail", containsString("Summe"));
    }

    @Test
    void t1_6_stufeWiderspruechlichZuWahrscheinlichkeiten() {
        stubDecision("D1", 0.97, 0.01, 0.01, 0.01, "[]");
        assertFehlerLokal();
    }

    @Test
    void t1_6_fehlendeStufe() {
        wm.stubFor(post(urlEqualTo(DECISION)).willReturn(ollama("kev",
                "{\"privacyLevel\":\"D0\",\"probabilities\":{\"D0\":1.0},\"piiTypes\":[]}")));
        assertFehlerLokal();
    }

    // ---------- T1.7 und T1.8: Antwortmodelle ----------

    @Test
    void t1_7_cloudNichtErreichbarFaelltAufLokalZurueck() {
        stubDecision("D0", 0.99, 0.01, 0, 0, "[]");
        wm.stubFor(post(urlEqualTo(CLOUD)).willReturn(aResponse().withStatus(503)));

        route("Erkläre TCP")
                .statusCode(200)
                .body("status", equalTo("ANSWERED"))
                .body("target", equalTo("LOCAL_COMPLEX"))
                .body("model", equalTo("gemma3:4b"))
                .body("reasons.reason", equalTo("FEHLER"))
                .body("reasons.detail", containsString("Cloud"))
                .body("answer", equalTo("Antwort lokal"));
    }

    @Test
    void t1_8_lokalesModellNichtErreichbarOhneCloud() {
        stubDecision("D1", 0.01, 0.97, 0.01, 0.01, "[\"Name\"]");
        wm.stubFor(post(urlEqualTo(LOCAL)).willReturn(aResponse().withStatus(500)));

        route("Hans Muster")
                .statusCode(503)
                .body("status", equalTo("ERROR"))
                .body("target", equalTo("LOCAL_COMPLEX"))
                .body("reasons.reason", equalTo("FEHLER"))
                .body("answer", nullValue());
        assertCloudNeverCalled();
    }

    @Test
    void cloudUndLokalFallenAusLiefert503OhneZweitenCloudVersuch() {
        stubDecision("D0", 0.99, 0.01, 0, 0, "[]");
        wm.stubFor(post(urlEqualTo(CLOUD)).willReturn(aResponse().withStatus(503)));
        wm.stubFor(post(urlEqualTo(LOCAL)).willReturn(aResponse().withStatus(500)));

        route("Erkläre TCP").statusCode(503).body("status", equalTo("ERROR"));
        wm.verify(1, postRequestedFor(urlEqualTo(CLOUD)));
    }

    // ---------- Dry Run, Zugriffsschutz, Eingabe ----------

    @Test
    void dryRunRuftKeinAntwortmodellAuf() {
        stubDecision("D0", 0.99, 0.01, 0, 0, "[]");
        given().header("X-API-Key", "test-key").contentType(ContentType.JSON)
                .body("{\"prompt\":\"Erkläre TCP\",\"dryRun\":true}")
                .post("/route")
                .then().statusCode(200)
                .body("status", equalTo("DRY_RUN"))
                .body("target", equalTo("CLOUD"))
                .body("answer", nullValue())
                .body("timings.decisionMs", notNullValue());
        assertCloudNeverCalled();
        wm.verify(0, postRequestedFor(urlEqualTo(LOCAL)));
    }

    @Test
    void ohneApiKey401() {
        given().contentType(ContentType.JSON).body("{\"prompt\":\"x\"}")
                .post("/route").then().statusCode(401);
        wm.verify(0, postRequestedFor(urlEqualTo(DECISION)));
    }

    @Test
    void falscherApiKey401() {
        given().header("X-API-Key", "falsch").contentType(ContentType.JSON).body("{\"prompt\":\"x\"}")
                .post("/route").then().statusCode(401)
                .contentType(containsString("charset=UTF-8"))
                .body("error", equalTo("X-API-Key fehlt oder ist ungültig"));
    }

    @Test
    void healthOhneApiKey() {
        given().get("/q/health").then().statusCode(200);
    }

    @Test
    void openApiOhneApiKeyMitSchluesselfeld() {
        given().get("/q/openapi?format=json").then().statusCode(200)
                .body("components.securitySchemes.apiKey.name", equalTo("X-API-Key"))
                .body("paths.'/route'.post.security[0].apiKey", notNullValue());
        given().get("/q/swagger-ui/").then().statusCode(200);
    }

    @Test
    void leererPrompt400() {
        given().header("X-API-Key", "test-key").contentType(ContentType.JSON).body("{\"prompt\":\"  \"}")
                .post("/route").then().statusCode(400);
    }

    @Test
    void entscheidungsmodellErhaeltSchemaUndTemperaturNull() {
        stubDecision("D0", 0.99, 0.01, 0, 0, "[]");
        route("Erkläre TCP").statusCode(200);
        wm.verify(postRequestedFor(urlEqualTo(DECISION))
                .withRequestBody(matchingJsonPath("$.model", WireMock.equalTo("kev")))
                .withRequestBody(matchingJsonPath("$.stream", WireMock.equalTo("false")))
                .withRequestBody(matchingJsonPath("$.options.temperature", WireMock.equalTo("0")))
                .withRequestBody(matchingJsonPath("$.format.required[0]", WireMock.equalTo("privacyLevel")))
                .withRequestBody(matchingJsonPath("$.messages[1].content", WireMock.equalTo("Erkläre TCP"))));
    }

    // ---------- Hilfsmethoden ----------

    private ValidatableResponse route(String prompt) {
        return given().header("X-API-Key", "test-key").contentType(ContentType.JSON)
                .body(java.util.Map.of("prompt", prompt))
                .post("/route")
                .then();
    }

    private ValidatableResponse assertFehlerLokal() {
        ValidatableResponse r = route("Erkläre TCP")
                .statusCode(200)
                .body("target", equalTo("LOCAL_COMPLEX"))
                .body("model", equalTo("gemma3:4b"))
                .body("reasons.reason", equalTo("FEHLER"))
                .body("answer", equalTo("Antwort lokal"));
        assertCloudNeverCalled();
        return r;
    }

    private void assertCloudNeverCalled() {
        wm.verify(0, postRequestedFor(urlEqualTo(CLOUD)));
    }

    private void stubDecision(String level, double d0, double d1, double d2, double d3, String pii) {
        wm.stubFor(post(urlEqualTo(DECISION)).willReturn(ollama("kev", decisionJson(level, d0, d1, d2, d3, pii))));
    }

    private void stubAnswer(String path, String model, String text) {
        wm.stubFor(post(urlEqualTo(path)).willReturn(ollama(model, text)));
    }

    private static String decisionJson(String level, double d0, double d1, double d2, double d3, String pii) {
        return "{\"privacyLevel\":\"" + level + "\",\"probabilities\":{\"D0\":" + d0 + ",\"D1\":" + d1
                + ",\"D2\":" + d2 + ",\"D3\":" + d3 + "},\"piiTypes\":" + pii + "}";
    }

    private static com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder ollama(String model, String content) {
        String escaped = content.replace("\\", "\\\\").replace("\"", "\\\"");
        return aResponse().withStatus(200).withHeader("Content-Type", "application/json")
                .withBody("{\"model\":\"" + model + "\",\"message\":{\"role\":\"assistant\",\"content\":\""
                        + escaped + "\"},\"done\":true}");
    }
}
