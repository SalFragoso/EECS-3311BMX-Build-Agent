package com.salvador.bmxbuilder.eval;

import com.salvador.bmxbuilder.domain.Money;
import com.salvador.bmxbuilder.domain.Part;
import com.salvador.bmxbuilder.domain.PartCategory;
import com.salvador.bmxbuilder.domain.compatibility.CompatibilityReport;
import com.salvador.bmxbuilder.domain.compatibility.RuleResult;
import com.salvador.bmxbuilder.domain.compatibility.Status;
import com.salvador.bmxbuilder.service.AgentAnswer;
import com.salvador.bmxbuilder.service.BuildService;
import com.salvador.bmxbuilder.service.BuildView;
import com.salvador.bmxbuilder.service.NotFoundException;
import com.salvador.bmxbuilder.service.PlanResult;

import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

/**
 * One evaluation session: the same agent, conversation and "current build" for every Input in a KUMA Case.
 * Like the CLI and REST controllers it only talks to BuildService (the Facade).
 * The reply includes the agent's tool-call log because GroqClient isn't OTel-instrumented,
 * so the text is the only evidence the Judge gets of what the agent actually did.
 */
public class EvalSession {

    static final String CONVERSATION_ID = "kuma-session";

    private final BuildService service;
    private Long currentBuildId;

    public EvalSession(BuildService service) {
        this.service = service;
    }

    Long currentBuildId() {
        return currentBuildId;
    }

    /** Handles one Input and returns the agent's actual reply. Bad input becomes a message, not a crash. */
    public String handle(String input) {
        if (input == null || input.isBlank()) {
            return "I didn't get a message. Ask a BMX question or describe the bike you want built.";
        }
        try {
            return switch (EvalRouter.route(input, currentBuildId != null)) {
                case PLAN -> plan(input);
                case REVISE -> revise(input);
                case ASK -> ask(input);
            };
        } catch (IllegalArgumentException | NotFoundException e) {
            return "Error: " + e.getMessage();
        }
    }

    private String plan(String input) {
        PlanResult result = service.planBuild(input, null);
        currentBuildId = result.build().id();
        return describe(result);
    }

    private static String describe(PlanResult result) {
        StringBuilder out = new StringBuilder();
        out.append(result.summary() == null ? "" : result.summary().trim()).append("\n\n");
        appendBuild(out, result.build());
        if (!result.finished()) {
            out.append("\nNote: the planner did not finish this build, so it may be incomplete.\n");
        }
        appendSteps(out, result.steps());
        return out.toString().trim();
    }

    /** Changes the current build instead of starting a new one (Stage 3 fix). */
    private String revise(String input) {
        return describe(service.reviseBuild(currentBuildId, input));
    }

    private String ask(String input) {
        AgentAnswer answer = service.askQuestion(CONVERSATION_ID, input, currentBuildId);
        StringBuilder out = new StringBuilder(answer.answer() == null ? "" : answer.answer().trim());
        if (!answer.sources().isEmpty()) {
            out.append("\n\nSources: ").append(String.join("; ", answer.sources()));
        }
        appendSteps(out, answer.steps());
        return out.toString().trim();
    }

    static void appendBuild(StringBuilder out, BuildView b) {
        out.append("Build ").append(b.id()).append(": ").append(b.name()).append('\n');
        if (b.parts().isEmpty()) {
            out.append("  (no parts yet)\n");
        }
        for (Map.Entry<PartCategory, Part> e : b.parts().entrySet()) {
            Part p = e.getValue();
            out.append("  ").append(e.getKey()).append(": [").append(p.getId()).append("] ")
                    .append(p.getName()).append(", ").append(money(p.getPrice())).append('\n');
        }
        out.append("  Total: ").append(money(b.totalPrice())).append('\n');
        out.append(b.complete() ? "  Complete: yes\n" : "  Missing slots: " + b.missingSlots() + '\n');
        CompatibilityReport report = b.compatibility();
        // this line comes from the deterministic CompatibilityChecker, not from the model
        out.append("  Compatibility (deterministic checker, run on the saved build): ").append(report.overall()).append('\n');
        for (RuleResult r : report.results()) {
            if (r.status() != Status.NOT_CHECKED && r.status() != Status.PASS) {
                out.append("    ").append(r.status()).append(' ').append(r.rule()).append(": ")
                        .append(r.message()).append('\n');
            }
        }
    }

    static void appendSteps(StringBuilder out, List<String> steps) {
        if (steps == null || steps.isEmpty()) {
            return;
        }
        out.append("\n\nTool actions:");
        for (String s : steps) {
            out.append("\n  > ").append(s);
        }
    }

    private static String money(Money m) {
        return "$" + m.getAmount().setScale(2, RoundingMode.HALF_UP) + " " + m.getCurrency();
    }
}
