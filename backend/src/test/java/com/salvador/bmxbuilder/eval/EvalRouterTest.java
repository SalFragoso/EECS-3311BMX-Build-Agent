package com.salvador.bmxbuilder.eval;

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
}
