package com.salvador.bmxbuilder.eval;

import com.salvador.bmxbuilder.BackendApplication;
import com.salvador.bmxbuilder.agent.llm.GroqClient;
import com.salvador.bmxbuilder.service.BuildService;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.context.ConfigurableApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import java.io.BufferedReader;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * KUMA evaluation entry point: {@code java -jar my-agent.jar --eval-session}.
 * Follows the course template's EvalMain: one application session per Case, one JSON line in and
 * one JSON line out per Input, until EOF. stdout carries only the JSON replies; Spring's logs and
 * every other diagnostic go to stderr.
 */
public final class EvalMain {

    public static final String FLAG = "--eval-session";

    /** The runner gives each Input 120s; stop waiting on Groq well before that and reply honestly. */
    static final Duration INPUT_TIME_BUDGET = Duration.ofSeconds(95);

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private EvalMain() {
    }

    /** Starts the Spring app without a web server, runs the session loop and exits. */
    public static void start(String[] args) {
        if (args.length != 1 || !FLAG.equals(args[0])) {
            System.err.println("Usage: java -jar my-agent.jar " + FLAG);
            System.exit(2);
        }
        // Keep the real stdout for JSON only. Anything else printed to System.out (banner, logs) goes to stderr.
        PrintStream jsonOut = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
        System.setOut(System.err);

        int code;
        SpringApplication app = new SpringApplication(BackendApplication.class);
        app.setAdditionalProfiles("eval");
        app.setWebApplicationType(WebApplicationType.NONE);
        try (ConfigurableApplicationContext context = app.run()) {
            EvalSession session = new EvalSession(context.getBean(BuildService.class));
            BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
            code = run(in, jsonOut, input -> GroqClient.withDeadline(INPUT_TIME_BUDGET, () -> session.handle(input)));
        } catch (RuntimeException e) {
            System.err.println("Evaluation failed to start: " + e.getMessage());
            code = 1;
        }
        jsonOut.flush();
        System.exit(code);
    }

    /**
     * The JSON-line protocol, separate from Spring so it can be unit tested.
     * Returns 0 after EOF, or 1 if a line can't be read or the agent throws.
     */
    static int run(BufferedReader in, PrintStream out, Function<String, String> agent) {
        try {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                Map<?, ?> request = JSON.readValue(line, Map.class);
                Object id = request.get("id");
                Object input = request.get("input");
                if (id == null || !(input instanceof String text)) {
                    System.err.println("Evaluation request is missing id or text input.");
                    return 1;
                }
                String answer = agent.apply(text);
                Map<String, Object> reply = new LinkedHashMap<>();
                reply.put("id", id);
                reply.put("output", answer);
                // GroqClient makes its own HTTP calls, so no OTel spans are exported. Never claim otherwise.
                reply.put("telemetry_export_ok", false);
                out.println(JSON.writeValueAsString(reply));
                out.flush();
                if (out.checkError()) {
                    System.err.println("Response pipe closed.");
                    return 1;
                }
            }
            return 0;
        } catch (IOException | RuntimeException e) {
            System.err.println("Evaluation failed: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            return 1;
        }
    }
}
