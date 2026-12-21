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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Validierung der System-One-Antwort auf die choice-Frage von Entscheid 1. */
class PrivacyDecisionParserTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final PrivacyDecisionParser parser = new PrivacyDecisionParser(0.05);

    private PrivacyDecision parse(String json) throws Exception {
        return parser.parse(mapper.readTree(json));
    }

    @Test
    void gueltigeAntwort() throws Exception {
        PrivacyDecision d = parse("""
                {"type":"choice","choice":"D1",
                 "probabilities":{"D0":0.05,"D1":0.9,"D2":0.03,"D3":0.02},"confidence":0.71}""");
        assertEquals(PrivacyLevel.D1, d.level());
        assertEquals(0.9, d.probability(PrivacyLevel.D1));
        assertEquals(0.71, d.confidence());
        assertEquals(0, d.piiTypes().size());
    }

    @Test
    void ohneConfidenceErlaubt() throws Exception {
        PrivacyDecision d = parse("""
                {"type":"choice","choice":"D0","probabilities":{"D0":1,"D1":0,"D2":0,"D3":0}}""");
        assertNull(d.confidence());
    }

    @Test
    void fehlendeAntwort() {
        assertThrows(InvalidDecisionException.class, () -> parser.parse(null));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "[]",
            "{}",
            "{\"type\":\"score\",\"choice\":\"D0\",\"probabilities\":{\"D0\":1,\"D1\":0,\"D2\":0,\"D3\":0}}",
            "{\"type\":\"choice\",\"probabilities\":{\"D0\":1,\"D1\":0,\"D2\":0,\"D3\":0}}",
            "{\"type\":\"choice\",\"choice\":\"D5\",\"probabilities\":{\"D0\":1,\"D1\":0,\"D2\":0,\"D3\":0}}",
            "{\"type\":\"choice\",\"choice\":\"D0\"}",
            "{\"type\":\"choice\",\"choice\":\"D0\",\"probabilities\":{\"D0\":1,\"D1\":0,\"D2\":0}}",
            "{\"type\":\"choice\",\"choice\":\"D0\",\"probabilities\":{\"D0\":\"hoch\",\"D1\":0,\"D2\":0,\"D3\":0}}",
            "{\"type\":\"choice\",\"choice\":\"D0\",\"probabilities\":{\"D0\":1.2,\"D1\":-0.2,\"D2\":0,\"D3\":0}}",
            "{\"type\":\"choice\",\"choice\":\"D0\",\"probabilities\":{\"D0\":0.6,\"D1\":0.6,\"D2\":0,\"D3\":0}}",
            "{\"type\":\"choice\",\"choice\":\"D0\",\"probabilities\":{\"D0\":0.2,\"D1\":0.8,\"D2\":0,\"D3\":0}}"
    })
    void ungueltigeAntworten(String raw) {
        assertThrows(InvalidDecisionException.class, () -> parse(raw));
    }
}
