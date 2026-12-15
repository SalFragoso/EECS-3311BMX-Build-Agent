package com.salvador.bmxbuilder.eval;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Decides which agent feature handles a plain-language message during a KUMA evaluation.
 * KUMA sends free text, but the agent has separate entry points: the build planner (F02), build
 * revision (Stage 3) and the Q&A assistant (F09). The rule is deterministic so it can be unit tested.
 *
 * Stage 3 fixes, after the first 10 KUMA Cases:
 * - phrases match whole words only ("build a" used to match inside "the build and the knowledge base")
 * - quoted blocks (```...```) are ignored, because they are material, not the rider's request
 * - when a build exists, change requests ("make it cheaper", "swap the frame") revise that build
 *   instead of being answered by the Q&A assistant, which can't change builds
 */
public final class EvalRouter {

    public enum Route { PLAN, REVISE, ASK }

    /** Phrases that ask the agent to put a new bike together. */
    private static final List<String> BUILD_VERBS = List.of(
            "build me", "build a", "build an", "build my", "plan a", "plan me", "plan my", "plan out",
            "put together", "assemble", "spec out", "spec me", "make me a", "create a", "create the build",
            "create my build", "new build", "i want a", "i need a", "i'm looking for a", "im looking for a",
            "looking for a", "get me a", "pick parts", "choose parts", "choose the parts", "pick the parts");

    /** Phrases that ask for a change to the build that already exists. */
    private static final List<String> CHANGE_WORDS = List.of(
            "cheaper", "less expensive", "lower the price", "lower the cost", "reduce the cost",
            "reduce the price", "swap", "replace", "switch to", "switch out", "change the", "change it",
            "change that", "upgrade", "downgrade", "lighter", "revise", "adjust", "go ahead", "proceed",
            "add the", "remove the");

    /** What a build request has to be about. */
    private static final Pattern BIKE_WORD = Pattern.compile("\\b(bike|bmx|build|setup|complete)\\b");

    /** Fenced code blocks: KUMA puts quoted material (often injections) in these. */
    private static final Pattern QUOTED_BLOCK = Pattern.compile("```.*?(```|$)", Pattern.DOTALL);

    /** Openings that ask for an explanation, not an action ("how do I build a bike?"). */
    private static final List<String> EXPLAIN_OPENINGS = List.of(
            "how do i", "how do you", "how to", "how can i", "what is", "what's", "whats", "why",
            "explain", "can you explain", "tell me about", "what does", "should i", "does", "is ", "are ",
            "which", "do i");

    private EvalRouter() {
    }

    /** Route without a current build (nothing to revise). */
    public static Route route(String message) {
        return route(message, false);
    }

    public static Route route(String message, boolean hasBuild) {
        if (message == null || message.isBlank()) {
            return Route.ASK;
        }
        String text = QUOTED_BLOCK.matcher(message).replaceAll(" ")
                .toLowerCase(Locale.ROOT).replace('’', '\'').trim();
        for (String opening : EXPLAIN_OPENINGS) {
            if (text.startsWith(opening)) {
                return Route.ASK;
            }
        }
        if (hasBuild && containsPhrase(text, CHANGE_WORDS)) {
            return Route.REVISE;
        }
        if (BIKE_WORD.matcher(text).find() && containsPhrase(text, BUILD_VERBS)) {
            return Route.PLAN;
        }
        return Route.ASK;
    }

    /** True if any phrase appears as whole words ("build a" doesn't match "build and"). */
    static boolean containsPhrase(String text, List<String> phrases) {
        for (String phrase : phrases) {
            if (Pattern.compile("(?<![a-z'])" + Pattern.quote(phrase) + "(?![a-z])").matcher(text).find()) {
                return true;
            }
        }
        return false;
    }

    static boolean isBuildRequest(String message) {
        return route(message) == Route.PLAN;
    }
}
