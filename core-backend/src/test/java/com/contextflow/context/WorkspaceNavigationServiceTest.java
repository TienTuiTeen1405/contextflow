package com.contextflow.context;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.context.repository.WorkspaceLookupRepository;
import com.contextflow.context.service.impl.WorkspaceNavigationServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class WorkspaceNavigationServiceTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void resolveSearchTypesDefaultsAndRejectsUnknownTypes() {
        assertEquals(
                Set.of("TURN", "KB_ITEM", "SOT_RECORD", "CHAPTER"),
                WorkspaceNavigationServiceImpl.resolveSearchTypes(null));
        assertEquals(
                Set.of("KB_ITEM", "SOT_RECORD"),
                WorkspaceNavigationServiceImpl.resolveSearchTypes(
                        List.of("KB_ITEM", "SOT_RECORD")));
        assertThrows(
                ApiProblem.class,
                () -> WorkspaceNavigationServiceImpl.resolveSearchTypes(List.of("UNKNOWN")));
    }

    @Test
    void truncateSnippetAndExtractUserTextHandleBoundaries() {
        assertEquals("", WorkspaceLookupRepository.truncateSnippet(null));
        assertEquals("short", WorkspaceLookupRepository.truncateSnippet("  short  "));
        assertEquals(200, WorkspaceLookupRepository.truncateSnippet("x".repeat(250)).length());

        String blocksJson =
                "[{\"type\":\"TEXT\",\"text\":\"Hello\"},{\"type\":\"QUOTE_REF\",\"quote_ref_id\":\"q1\"},{\"type\":\"TEXT\",\"text\":\"World\"}]";
        assertEquals("Hello\nWorld", WorkspaceLookupRepository.extractUserText(mapper, blocksJson));
    }
}
