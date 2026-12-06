package com.contextflow.export.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.common.api.ApiProblemHandler;
import com.contextflow.common.api.CorrelationIdFilter;
import com.contextflow.common.config.SecurityConfiguration;
import com.contextflow.export.service.ExportService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Without the local-demo profile every export route stays closed (401). */
@WebMvcTest(
        controllers = ExportController.class,
        properties = {
            "contextflow.web.allowed-origins=http://localhost:3000",
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties"
        })
@Import({SecurityConfiguration.class, CorrelationIdFilter.class, ApiProblemHandler.class})
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class ExportSecurityTest {
    private final MockMvc mvc;

    @MockitoBean private ExportService exportService;

    @Test
    void exportRoutesRequireAuthenticationInDefaultProfile() throws Exception {
        UUID exportId = UUID.randomUUID();
        for (MockHttpServletRequestBuilder request :
                List.of(
                        post("/api/v1/exports").header("Idempotency-Key", "key"),
                        get("/api/v1/exports/{exportId}", exportId),
                        get("/api/v1/exports/{exportId}/download", exportId))) {
            mvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
        }
        verifyNoInteractions(exportService);
    }
}
