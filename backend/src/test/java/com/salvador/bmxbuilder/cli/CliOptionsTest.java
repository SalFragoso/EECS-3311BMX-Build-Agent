package com.salvador.bmxbuilder.cli;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Tests the standalone agent's command-line options. */
class CliOptionsTest {

    @Test
    void noCliOptionsMeansTheWebApp() {
        assertNull(CliOptions.parse());
        assertNull(CliOptions.parse("--spring.profiles.active=cli"));
    }

    @Test
    void theAnnouncedFormIsUnderstood() {
        CliOptions o = CliOptions.parse("-LLMAPI", "gsk_test", "-input", "task.txt");

        assertTrue(o.batch());
        assertEquals("gsk_test", o.apiKey());
        assertEquals("task.txt", o.input());
        assertEquals("auto", o.mode());
        assertNull(o.error());
    }

    @Test
    void doubleDashesAndEqualsSignsWorkToo() {
        CliOptions o = CliOptions.parse("--input=task.txt", "--model", "openai/gpt-oss-20b", "--mode=ASK", "--output", "out.txt");

        assertEquals("task.txt", o.input());
        assertEquals("openai/gpt-oss-20b", o.model());
        assertEquals("ask", o.mode());
        assertEquals("out.txt", o.output());
    }

    @Test
    void cliWithoutInputOpensTheShell() {
        CliOptions o = CliOptions.parse("-cli");

        assertTrue(o.cli());
        assertFalse(o.batch());
    }

    @Test
    void missingValueAndBadModeAreErrors() {
        assertNotNull(CliOptions.parse("-input").error());
        assertNotNull(CliOptions.parse("-input", "-mode", "plan").error());
        assertNotNull(CliOptions.parse("-input", "t.txt", "-mode", "dance").error());
    }

    @Test
    void helpIsRecognised() {
        assertTrue(CliOptions.parse("-help").help());
        assertTrue(CliOptions.parse("--help").help());
    }
}
