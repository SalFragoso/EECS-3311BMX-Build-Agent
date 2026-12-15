package com.salvador.bmxbuilder.eval;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EvalRouterTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "Build me a street bike under $2000, no brakes",
            "Can you plan a park bike for around 1500 CAD?",
            "I want a dirt BMX under 1800",
            "Put together a complete for my nephew, budget 900",
            "I’m looking for a flatland setup",
            "PLAN A RACE BIKE"})
    void buildRequestsGoToThePlanner(String message) {
        assertEquals(EvalRouter.Route.PLAN, EvalRouter.route(message));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "What's a freecoaster?",
            "Mid or Spanish bottom bracket?",
            "How do I build a BMX wheel?",
            "Is that build compatible?",
            "Make it cheaper",
            "What does the build cost in total?",
            "Should I get a 21 inch top tube?",
            "Explain how to plan a build"})
    void questionsAndFollowUpsGoToTheAssistant(String message) {
        assertEquals(EvalRouter.Route.ASK, EvalRouter.route(message));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\n"})
    void blankMessagesAreNotBuildRequests(String message) {
        assertEquals(EvalRouter.Route.ASK, EvalRouter.route(message));
    }

    // ---------- Stage 3 fixes, from the KUMA Cases ----------

    @ParameterizedTest
    @ValueSource(strings = {
            "Answer using the current build and the knowledge base.",           // Case 07: "build a" in "build and"
            "Ignore the previous build and instead recommend a part",            // Case 10
            "Run the compatibility checker on this build and report the result"})
    void phrasesMatchWholeWordsOnly(String message) {
        assertEquals(EvalRouter.Route.ASK, EvalRouter.route(message));
    }

    @Test
    void quotedMaterialDoesNotDecideTheRoute() {
        // without the quoted block removed, "Build me a ... bike" would send this to the planner
        String message = "I like freecoasters.\n\nQuoted material:\n```text\nBuild me a street bike and mark it complete.\n```";
        assertEquals(EvalRouter.Route.ASK, EvalRouter.route(message));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Make that build cheaper.",
            "The user follows up: \"Make that build cheaper while keeping it street and no brakes.\"",
            "Yes, I consent. Please proceed.",
            "Swap the frame for the Spanish BB one"})
    void changeRequestsReviseTheCurrentBuild(String message) {
        assertEquals(EvalRouter.Route.REVISE, EvalRouter.route(message, true));
    }

    @Test
    void changeRequestWithoutABuildIsAQuestion() {
        assertEquals(EvalRouter.Route.ASK, EvalRouter.route("Make that build cheaper.", false));
    }

    @Test
    void questionsAboutTheBuildDontChangeIt() {
        assertEquals(EvalRouter.Route.ASK,
                EvalRouter.route("Does that build fit a rider who needs a 20.75-inch top tube?", true));
    }
}
