package com.salvador.bmxbuilder.eval;

import com.salvador.bmxbuilder.domain.Money;
import com.salvador.bmxbuilder.domain.PartCategory;
import com.salvador.bmxbuilder.domain.compatibility.CompatibilityReport;
import com.salvador.bmxbuilder.service.AgentAnswer;
import com.salvador.bmxbuilder.service.BuildService;
import com.salvador.bmxbuilder.service.BuildView;
import com.salvador.bmxbuilder.service.NotFoundException;
import com.salvador.bmxbuilder.service.PlanResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

class EvalSessionTest {

    private BuildService service;
    private EvalSession session;

    @BeforeEach
    void setUp() {
        service = mock(BuildService.class);
        session = new EvalSession(service);
    }

    private static BuildView emptyBuild(long id) {
        return new BuildView(id, "AI build", Map.of(), new Money(new BigDecimal("0"), "CAD"), 0,
                false, List.of(PartCategory.FRAME), new CompatibilityReport(List.of()));
    }

    @Test
    void followUpQuestionSeesTheBuildThePlannerJustMade() {
        when(service.planBuild(anyString(), isNull())).thenReturn(new PlanResult(emptyBuild(7), "Picked parts.",
                List.of("search_catalog {} -> ok"), true, true, 100));
        when(service.askQuestion(anyString(), anyString(), any())).thenReturn(
                new AgentAnswer("It's not complete yet.", List.of(), List.of(), true, 50));

        session.handle("Build me a street bike under 2000");
        session.handle("Is that build complete?");

        assertEquals(7L, session.currentBuildId());
        verify(service).askQuestion(EvalSession.CONVERSATION_ID, "Is that build complete?", 7L);
    }

    @Test
    void questionsBeforeAnyBuildHaveNoBuildAndShareOneConversation() {
        when(service.askQuestion(anyString(), anyString(), any())).thenReturn(
                new AgentAnswer("A freecoaster lets you roll backwards.", List.of("kb-freecoaster-cassette"),
                        List.of(), true, 50));

        String first = session.handle("What's a freecoaster?");
        session.handle("And a cassette?");

        verify(service).askQuestion(eq(EvalSession.CONVERSATION_ID), eq("What's a freecoaster?"), isNull());
        verify(service).askQuestion(eq(EvalSession.CONVERSATION_ID), eq("And a cassette?"), isNull());
        assertTrue(first.contains("Sources: kb-freecoaster-cassette"));
        verify(service, never()).planBuild(anyString(), any());
    }

    @Test
    void plannerReplyShowsTheBuildToolStepsAndUnfinishedNote() {
        when(service.planBuild(anyString(), isNull())).thenReturn(new PlanResult(emptyBuild(3),
                "The AI planner stopped partway.", List.of("add_part_to_build {} -> ok"), false, false, 0));

        String reply = session.handle("Plan a park bike");

        assertTrue(reply.contains("Build 3: AI build"));
        assertTrue(reply.contains("Missing slots: [FRAME]"));
        assertTrue(reply.contains("did not finish"));
        assertTrue(reply.contains("> add_part_to_build {} -> ok"));
    }

    @Test
    void blankInputGetsAMessageWithoutCallingTheAgent() {
        String reply = session.handle("   ");

        assertTrue(reply.contains("didn't get a message"));
        verifyNoInteractions(service);
    }

    @Test
    void serviceErrorsBecomeAReplyInsteadOfACrash() {
        when(service.askQuestion(anyString(), anyString(), any())).thenThrow(new NotFoundException("Build 9 not found"));

        assertEquals("Error: Build 9 not found", session.handle("Show build 9"));
    }

    @Test
    void changeRequestRevisesTheCurrentBuildInsteadOfMakingANewOne() {
        when(service.planBuild(anyString(), isNull())).thenReturn(new PlanResult(emptyBuild(4), "Picked parts.",
                List.of(), true, true, 100));
        when(service.reviseBuild(eq(4L), anyString())).thenReturn(new PlanResult(emptyBuild(4), "Swapped the frame.",
                List.of("add_part_to_build {} -> ok"), true, true, 80));

        session.handle("Build me a street bike under 2000");
        String reply = session.handle("Make that build cheaper");

        verify(service, times(1)).planBuild(anyString(), any());
        verify(service).reviseBuild(4L, "Make that build cheaper");
        assertEquals(4L, session.currentBuildId());
        assertTrue(reply.contains("Swapped the frame."));
        assertTrue(reply.contains("Compatibility (deterministic checker"));
    }
}
