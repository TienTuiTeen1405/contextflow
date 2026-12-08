package com.contextflow.project.deletion;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.common.api.ApiProblemHandler;
import com.contextflow.common.api.CorrelationIdFilter;
import com.contextflow.common.config.SecurityConfiguration;
import com.contextflow.project.deletion.controller.DeletionController;
import com.contextflow.project.deletion.dto.DeletionAcceptedResponse;
import com.contextflow.project.deletion.dto.DeletionSessionResponse;
import com.contextflow.project.deletion.dto.DeletionSessionStatus;
import com.contextflow.project.deletion.dto.DeletionTargetType;
import com.contextflow.project.deletion.dto.ProjectDeletionPreviewResponse;
import com.contextflow.project.deletion.service.DeletionExecutionService;
import com.contextflow.project.deletion.service.DeletionSessionService;
import com.contextflow.project.deletion.service.ProjectDeletionService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
        controllers = DeletionController.class,
        properties = {
            "contextflow.web.allowed-origins=http://localhost:3000",
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties"
        })
@ActiveProfiles("local-demo")
@Import({SecurityConfiguration.class, CorrelationIdFilter.class, ApiProblemHandler.class})
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class DeletionRequestValidationTest {
    private final MockMvc mvc;

    @MockitoBean private ProjectDeletionService projectDeletionService;
    @MockitoBean private DeletionSessionService deletionSessionService;
    @MockitoBean private DeletionExecutionService deletionExecutionService;

    @Test
    void rejectsInvalidPayloadsAndMissingHeaders() throws Exception {
        UUID projectId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        UUID stageId = UUID.randomUUID();

        mvc.perform(
                        delete("/api/v1/projects/{projectId}", projectId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"confirmProjectName\":\"Demo\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mvc.perform(
                        delete("/api/v1/projects/{projectId}", projectId)
                                .header("Idempotency-Key", "k1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"confirmProjectName\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/confirm-knowledge",
                                        projectId,
                                        sessionId,
                                        stageId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"items\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/skip",
                                        projectId,
                                        sessionId,
                                        stageId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mvc.perform(
                        post(
                                "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/execute",
                                projectId,
                                sessionId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        verifyNoInteractions(
                projectDeletionService, deletionSessionService, deletionExecutionService);
    }

    @Test
    void allowsAllTenDeletionRoutesInLocalDemoProfile() throws Exception {
        UUID projectId = UUID.randomUUID();
        UUID convId = UUID.randomUUID();
        UUID stageId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        Instant now = Instant.now();

        DeletionSessionResponse session =
                DeletionSessionResponse.builder()
                        .sessionId(sessionId)
                        .projectId(projectId)
                        .targetType(DeletionTargetType.CONVERSATION)
                        .targetId(convId)
                        .status(DeletionSessionStatus.PREPARING)
                        .canExecute(false)
                        .createdAt(now)
                        .updatedAt(now)
                        .stages(List.of())
                        .build();

        when(projectDeletionService.preview(projectId))
                .thenReturn(
                        ProjectDeletionPreviewResponse.builder()
                                .projectId(projectId)
                                .projectName("Demo")
                                .build());
        when(projectDeletionService.initiateDelete(eq(projectId), eq("k1"), any()))
                .thenReturn(
                        DeletionAcceptedResponse.builder()
                                .deletionSessionId(sessionId)
                                .jobId(UUID.randomUUID())
                                .projectId(projectId)
                                .status("DELETING")
                                .build());
        when(deletionSessionService.startMainStageSession(projectId, convId, stageId))
                .thenReturn(session);
        when(deletionSessionService.startConversationSession(projectId, convId))
                .thenReturn(session);
        when(deletionSessionService.getSession(projectId, sessionId)).thenReturn(session);
        when(deletionSessionService.retryStage(projectId, sessionId, stageId)).thenReturn(session);
        when(deletionSessionService.confirmKnowledge(
                        eq(projectId), eq(sessionId), eq(stageId), any()))
                .thenReturn(session);
        when(deletionSessionService.skipStage(eq(projectId), eq(sessionId), eq(stageId), any()))
                .thenReturn(session);
        when(deletionSessionService.cancelSession(projectId, sessionId)).thenReturn(session);
        when(deletionExecutionService.executeSession(projectId, sessionId, "k2"))
                .thenReturn(session);

        mvc.perform(get("/api/v1/projects/{projectId}/deletion-preview", projectId))
                .andExpect(status().isOk());
        mvc.perform(
                        delete("/api/v1/projects/{projectId}", projectId)
                                .header("Idempotency-Key", "k1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"confirmProjectName\":\"Demo\"}"))
                .andExpect(status().isAccepted());
        mvc.perform(
                        post(
                                "/api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/deletion-sessions",
                                projectId,
                                convId,
                                stageId))
                .andExpect(status().isCreated());
        mvc.perform(
                        post(
                                "/api/v1/projects/{projectId}/conversations/{convId}/deletion-sessions",
                                projectId,
                                convId))
                .andExpect(status().isCreated());
        mvc.perform(
                        get(
                                "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}",
                                projectId,
                                sessionId))
                .andExpect(status().isOk());
        mvc.perform(
                        post(
                                "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/retry",
                                projectId,
                                sessionId,
                                stageId))
                .andExpect(status().isOk());
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/confirm-knowledge",
                                        projectId,
                                        sessionId,
                                        stageId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"items\":[{\"title\":\"Note\",\"content\":\"Body\"}]}"))
                .andExpect(status().isOk());
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/skip",
                                        projectId,
                                        sessionId,
                                        stageId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"skipWarningAcknowledged\":true}"))
                .andExpect(status().isOk());
        mvc.perform(
                        post(
                                "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/cancel",
                                projectId,
                                sessionId))
                .andExpect(status().isOk());
        mvc.perform(
                        post(
                                        "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/execute",
                                        projectId,
                                        sessionId)
                                .header("Idempotency-Key", "k2"))
                .andExpect(status().isOk());

        verify(projectDeletionService).preview(projectId);
        verify(projectDeletionService).initiateDelete(eq(projectId), eq("k1"), any());
        verify(deletionSessionService).startMainStageSession(projectId, convId, stageId);
        verify(deletionSessionService).startConversationSession(projectId, convId);
        verify(deletionSessionService).getSession(projectId, sessionId);
        verify(deletionSessionService).retryStage(projectId, sessionId, stageId);
        verify(deletionSessionService)
                .confirmKnowledge(eq(projectId), eq(sessionId), eq(stageId), any());
        verify(deletionSessionService).skipStage(eq(projectId), eq(sessionId), eq(stageId), any());
        verify(deletionSessionService).cancelSession(projectId, sessionId);
        verify(deletionExecutionService).executeSession(projectId, sessionId, "k2");
    }
}
