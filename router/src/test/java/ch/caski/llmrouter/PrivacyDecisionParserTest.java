package ch.caski.llmrouter;

import ch.caski.llmrouter.routing.InvalidDecisionException;
import ch.caski.llmrouter.routing.PrivacyDecision;
import ch.caski.llmrouter.routing.PrivacyDecisionParser;
import ch.caski.llmrouter.routing.PrivacyLevel;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PrivacyDecisionParserTest {

    private final PrivacyDecisionParser parser = new PrivacyDecisionParser(new ObjectMapper(), 0.05);

    @Test
    void gueltigeAusgabe() {
        PrivacyDecision d = parser.parse("""
                {"privacyLevel":"D1","probabilities":{"D0":0.05,"D1":0.9,"D2":0.03,"D3":0.02},
                 "piiTypes":["Name","Geburtsdatum"]}""");
        assertEquals(PrivacyLevel.D1, d.level());
        assertEquals(0.9, d.probability(PrivacyLevel.D1));
        assertEquals(2, d.piiTypes().size());
    }

    @Test
    void codeblockWirdEntfernt() {
        PrivacyDecision d = parser.parse("""
                ```json
                {"privacyLevel":"d0","probabilities":{"D0":0.97,"D1":0.01,"D2":0.01,"D3":0.01},"piiTypes":[]}
                ```""");
        assertEquals(PrivacyLevel.D0, d.level());
    }

    @Test
    void fehlendePiiTypesSindErlaubt() {
        PrivacyDecision d = parser.parse(
                "{\"privacyLevel\":\"D0\",\"probabilities\":{\"D0\":1,\"D1\":0,\"D2\":0,\"D3\":0}}");
        assertEquals(0, d.piiTypes().size());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "kein json",
            "[]",
            "{\"probabilities\":{\"D0\":1,\"D1\":0,\"D2\":0,\"D3\":0}}",
            "{\"privacyLevel\":\"D5\",\"probabilities\":{\"D0\":1,\"D1\":0,\"D2\":0,\"D3\":0}}",
            "{\"privacyLevel\":\"D0\",\"probabilities\":{\"D0\":1,\"D1\":0,\"D2\":0}}",
            "{\"privacyLevel\":\"D0\",\"probabilities\":{\"D0\":\"hoch\",\"D1\":0,\"D2\":0,\"D3\":0}}",
            "{\"privacyLevel\":\"D0\",\"probabilities\":{\"D0\":1.2,\"D1\":-0.2,\"D2\":0,\"D3\":0}}",
            "{\"privacyLevel\":\"D0\",\"probabilities\":{\"D0\":0.6,\"D1\":0.6,\"D2\":0,\"D3\":0}}",
            "{\"privacyLevel\":\"D0\",\"probabilities\":{\"D0\":0.2,\"D1\":0.8,\"D2\":0,\"D3\":0}}",
            "{\"privacyLevel\":\"D0\",\"probabilities\":{\"D0\":1,\"D1\":0,\"D2\":0,\"D3\":0},\"piiTypes\":\"Name\"}"
    })
    void ungueltigeAusgaben(String raw) {
        assertThrows(InvalidDecisionException.class, () -> parser.parse(raw));
    }
}
