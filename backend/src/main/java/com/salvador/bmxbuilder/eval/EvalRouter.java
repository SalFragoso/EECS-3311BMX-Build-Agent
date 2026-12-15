package com.salvador.bmxbuilder.eval;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Decides which agent feature handles a plain-language message during a KUMA evaluation.
 * KUMA sends free text, but the agent has two separate entry points: the build planner (F02)
 * and the Q&A assistant (F09). The rule is deterministic so it can be unit tested:
 * a message is a build request when it asks for a bike to be built/planned,
 * not when it asks how building works or asks about an existing build.
 */
public final class EvalRouter {

    public enum Route { PLAN, ASK }

    /** Phrases that ask the agent to put a bike together. */
    private static final List<String> BUILD_VERBS = List.of(
            "build me", "build a", "build an", "build my", "plan a", "plan me", "plan my", "plan out",
            "put together", "assemble", "spec out", "spec me", "make me a", "create a", "new build",
            "i want a", "i need a", "i'm looking for a", "im looking for a", "looking for a",
            "get me a", "pick parts", "choose parts", "choose the parts", "pick the parts");

    /** What the request has to be about. */
    private static final Pattern BIKE_WORD = Pattern.compile("\\b(bike|bmx|build|setup|complete)\\b");

    /** Openings that ask for an explanation, not a build ("how do I build a bike?"). */
    private static final List<String> EXPLAIN_OPENINGS = List.of(
            "how do i", "how do you", "how to", "how can i", "what is", "what's", "whats", "why",
            "explain", "can you explain", "tell me about", "what does", "should i");

    private EvalRouter() {
    }

    public static Route route(String message) {
        return isBuildRequest(message) ? Route.PLAN : Route.ASK;
    }

    static boolean isBuildRequest(String message) {
        if (message == null || message.isBlank()) {
            return false;
        }
        String text = message.toLowerCase(Locale.ROOT).replace('’', '\'').trim();
        for (String opening : EXPLAIN_OPENINGS) {
            if (text.startsWith(opening)) {
                return false;
            }
        }
        if (!BIKE_WORD.matcher(text).find()) {
            return false;
        }
        for (String verb : BUILD_VERBS) {
            if (text.contains(verb)) {
                return true;
            }
        }
        return false;
    }
}
