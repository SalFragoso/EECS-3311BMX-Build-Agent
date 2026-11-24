package com.salvador.bmxbuilder.cli;

import java.util.Locale;
import java.util.Set;

/**
 * Command-line options for the standalone agent, e.g.
 * {@code java -jar bmx-agent.jar -LLMAPI <groq key> -input task.txt}.
 * Options work with one or two dashes, and as "-input task.txt" or "-input=task.txt".
 *
 * @param cli    true when any CLI option was given (otherwise the jar starts the web GUI)
 * @param help   print the usage text and stop
 * @param input  task file to run without prompting (batch mode); null for the interactive shell
 * @param apiKey Groq API key for this run; null means use GROQ_API_KEY from .env or the environment
 * @param model  Groq model id for this run; null means the default in application.properties
 * @param mode   how to read the task file: auto, plan, ask or commands
 * @param output also write the agent's output to this file; null for the console only
 * @param error  what was wrong with the arguments, or null if they are fine
 */
public record CliOptions(boolean cli, boolean help, String input, String apiKey, String model,
                         String mode, String output, String error) {

    public static final Set<String> MODES = Set.of("auto", "plan", "ask", "commands");

    public static final String USAGE = """
            BMX Build Agent, standalone CLI

            Usage:
              java -jar bmx-agent.jar                                   start the web GUI (http://localhost:8080)
              java -jar bmx-agent.jar -cli                              interactive agent shell (type 'help')
              java -jar bmx-agent.jar -LLMAPI <groq key> -input task.txt   run the agent on a task file and exit

            Options:
              -input <file>     task file to run. The agent runs it, prints the result and exits.
              -LLMAPI <key>     Groq API key for this run. If left out, GROQ_API_KEY from .env
                                or the environment is used.
              -model <id>       Groq model to use (default: openai/gpt-oss-120b).
              -mode <mode>      how to read the task file:
                                  auto      (default) a list of CLI commands if the first line is one,
                                            otherwise a plain-language build request
                                  plan      the whole file is a build request for the AI planner (F02)
                                  ask       the whole file is a question for the BMX assistant (F09)
                                  commands  one CLI command per line, same as the interactive shell
              -output <file>    also save the agent's output to this file
              -cli              start the interactive shell instead of the GUI
              -help             show this text

            Example:
              java -jar bmx-agent.jar -input examples/plan-task.txt
            """;

    private static final Set<String> KNOWN = Set.of(
            "cli", "help", "h", "input", "llmapi", "api-key", "apikey", "model", "mode", "output");

    /** Returns null when no CLI option is present, so the caller can start the web app as usual. */
    public static CliOptions parse(String... args) {
        boolean any = false, help = false, cli = false;
        String input = null, apiKey = null, model = null, mode = "auto", output = null, error = null;

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (!arg.startsWith("-")) {
                continue;   // stray words are ignored, like Spring's own arguments
            }
            String name = arg.replaceFirst("^-{1,2}", "");
            String value = null;
            int eq = name.indexOf('=');
            if (eq >= 0) {
                value = name.substring(eq + 1);
                name = name.substring(0, eq);
            }
            name = name.toLowerCase(Locale.ROOT);
            if (!KNOWN.contains(name)) {
                continue;   // e.g. --spring.profiles.active=..., left for Spring
            }
            any = true;
            switch (name) {
                case "cli" -> cli = true;
                case "help", "h" -> help = true;
                default -> {
                    if (value == null) {
                        if (i + 1 >= args.length || args[i + 1].startsWith("-")) {
                            error = "-" + name + " needs a value";
                            continue;
                        }
                        value = args[++i];
                    }
                    switch (name) {
                        case "input" -> input = value;
                        case "llmapi", "api-key", "apikey" -> apiKey = value;
                        case "model" -> model = value;
                        case "output" -> output = value;
                        case "mode" -> {
                            mode = value.toLowerCase(Locale.ROOT);
                            if (!MODES.contains(mode)) {
                                error = "-mode must be one of " + MODES + ", not '" + value + "'";
                            }
                        }
                        default -> { }
                    }
                }
            }
        }
        if (!any) {
            return null;
        }
        return new CliOptions(true, help, input, apiKey, model, mode, output, error);
    }

    /** True when a task file was given, so the agent runs it and exits instead of opening the shell. */
    public boolean batch() {
        return input != null;
    }
}
