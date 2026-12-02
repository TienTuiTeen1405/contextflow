package com.contextflow.ai;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.ai.controller.ChatController;
import com.contextflow.ai.controller.UsageSummaryController;
import com.contextflow.ai.service.ChatOrchestratorService;
import com.contextflow.ai.service.ChatSseService;
import com.contextflow.ai.usage.UsageSummaryService;
import com.contextflow.common.api.CorrelationIdFilter;
import com.contextflow.common.config.SecurityConfiguration;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
        controllers = {ChatController.class, UsageSummaryController.class},
        properties = "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties")
@Import({SecurityConfiguration.class, CorrelationIdFilter.class})
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class ChatDefaultSecurityTest {
    private final MockMvc mvc;

    @MockitoBean private ChatOrchestratorService orchestratorService;
    @MockitoBean private ChatSseService sseService;
    @MockitoBean private UsageSummaryService usageSummaryService;

    @Test
    void defaultProfileDeniesAllChatRoutes() throws Exception {
        UUID reqId = UUID.randomUUID();
        for (var request :
                List.of(
                        post("/api/v1/ai/chat-requests"),
                        get("/api/v1/ai/requests/" + reqId),
                        get("/api/v1/ai/requests/" + reqId + "/events"),
                        post("/api/v1/ai/requests/" + reqId + "/cancel"),
                        get("/api/v1/me/usage-summary"))) {
            mvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().exists("X-Correlation-Id"))
                    .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
        }
        verifyNoInteractions(orchestratorService, sseService, usageSummaryService);
    }
}
