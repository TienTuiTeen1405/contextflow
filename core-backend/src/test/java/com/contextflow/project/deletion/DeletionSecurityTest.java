package com.contextflow.project.deletion;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.common.api.ApiProblemHandler;
import com.contextflow.common.api.CorrelationIdFilter;
import com.contextflow.common.config.SecurityConfiguration;
import com.contextflow.project.deletion.controller.DeletionController;
import com.contextflow.project.deletion.service.DeletionExecutionService;
import com.contextflow.project.deletion.service.DeletionSessionService;
import com.contextflow.project.deletion.service.ProjectDeletionService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Without the local-demo profile every deletion route stays closed (401). */
@WebMvcTest(
        controllers = DeletionController.class,
        properties = {
            "contextflow.web.allowed-origins=http://localhost:3000",
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties"
        })
@Import({SecurityConfiguration.class, CorrelationIdFilter.class, ApiProblemHandler.class})
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class DeletionSecurityTest {
    private final MockMvc mvc;

    @MockitoBean private ProjectDeletionService projectDeletionService;
    @MockitoBean private DeletionSessionService deletionSessionService;
    @MockitoBean private DeletionExecutionService deletionExecutionService;

    @Test
    void deletionRoutesRequireAuthenticationInDefaultProfile() throws Exception {
        UUID projectId = UUID.randomUUID();
        UUID convId = UUID.randomUUID();
        UUID stageId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();

        List<MockHttpServletRequestBuilder> requests =
                List.of(
                        get("/api/v1/projects/{projectId}/deletion-preview", projectId),
                        delete("/api/v1/projects/{projectId}", projectId)
                                .header("Idempotency-Key", "k1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"confirmProjectName\":\"Demo\"}"),
                        post(
                                "/api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/deletion-sessions",
                                projectId,
                                convId,
                                stageId),
                        post(
                                "/api/v1/projects/{projectId}/conversations/{convId}/deletion-sessions",
                                projectId,
                                convId),
                        get(
                                "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}",
                                projectId,
                                sessionId),
                        post(
                                "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/retry",
                                projectId,
                                sessionId,
                                stageId),
                        post(
                                "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/confirm-knowledge",
                                projectId,
                                sessionId,
                                stageId),
                        post(
                                "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/skip",
                                projectId,
                                sessionId,
                                stageId),
                        post(
                                "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/cancel",
                                projectId,
                                sessionId),
                        post(
                                        "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/execute",
                                        projectId,
                                        sessionId)
                                .header("Idempotency-Key", "k2"));

        for (MockHttpServletRequestBuilder request : requests) {
            mvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
        }
        verifyNoInteractions(
                projectDeletionService, deletionSessionService, deletionExecutionService);
    }
}
