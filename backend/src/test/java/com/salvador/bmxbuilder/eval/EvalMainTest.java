package com.salvador.bmxbuilder.eval;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The JSON-line protocol the KUMA runner (java_session.py) expects. */
class EvalMainTest {

    private final JsonMapper json = JsonMapper.builder().build();
    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private final PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);

    private static BufferedReader lines(String... lines) {
        return new BufferedReader(new StringReader(String.join("\n", lines) + "\n"));
    }

    private List<Map<?, ?>> replies() {
        List<Map<?, ?>> result = new ArrayList<>();
        for (String line : bytes.toString(StandardCharsets.UTF_8).split("\n")) {
            if (!line.isBlank()) {
                result.add(json.readValue(line, Map.class));
            }
        }
        return result;
    }

    @Test
    void oneReplyPerInputWithTheMatchingIdAndStateKeptBetweenInputs() {
        List<String> seen = new ArrayList<>();   // stands in for the agent's conversation memory
        int code = EvalMain.run(lines(
                "{\"id\":\"1\",\"input\":\"first\",\"otlp\":{}}",
                "{\"id\":\"2\",\"input\":\"second\",\"otlp\":{}}"), out, input -> {
            seen.add(input);
            return "turn " + seen.size() + " after " + seen;
        });

        assertEquals(0, code);
        List<Map<?, ?>> replies = replies();
        assertEquals(2, replies.size());
        assertEquals("1", replies.get(0).get("id"));
        assertEquals("2", replies.get(1).get("id"));
        assertEquals("turn 2 after [first, second]", replies.get(1).get("output"));
        assertEquals(false, replies.get(1).get("telemetry_export_ok"));
    }

    @Test
    void outputWithNewlinesAndQuotesStaysOneJsonLine() {
        EvalMain.run(lines("{\"id\":\"1\",\"input\":\"x\",\"otlp\":{}}"), out, input -> "line one\nsaid \"hi\"");

        List<Map<?, ?>> replies = replies();
        assertEquals(1, replies.size());
        assertEquals("line one\nsaid \"hi\"", replies.get(0).get("output"));
    }

    @Test
    void emptyStdinExitsCleanly() {
        assertEquals(0, EvalMain.run(new BufferedReader(new StringReader("")), out, input -> "unused"));
        assertEquals("", bytes.toString(StandardCharsets.UTF_8));
    }

    @Test
    void invalidJsonOrMissingInputExitsNonzero() {
        assertEquals(1, EvalMain.run(lines("not json"), out, input -> "unused"));
        assertEquals(1, EvalMain.run(lines("{\"id\":\"1\",\"otlp\":{}}"), out, input -> "unused"));
    }

    @Test
    void agentFailureExitsNonzeroWithoutWritingAReply() {
        int code = EvalMain.run(lines("{\"id\":\"1\",\"input\":\"x\",\"otlp\":{}}"), out, input -> {
            throw new IllegalStateException("boom");
        });

        assertEquals(1, code);
        assertTrue(replies().isEmpty());
    }
}
