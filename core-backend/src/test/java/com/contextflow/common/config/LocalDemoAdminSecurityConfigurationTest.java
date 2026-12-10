package com.contextflow.common.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.common.api.CorrelationIdFilter;
import com.contextflow.identity.UserIdentity;
import com.contextflow.identity.demo.LocalDemoAdminFilter;
import com.contextflow.identity.demo.LocalDemoAdminIdentity;
import com.contextflow.identity.demo.LocalDemoUserFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(
        controllers = LocalDemoAdminSecurityConfigurationTest.ProbeController.class,
        properties = {
            "contextflow.web.allowed-origins=http://localhost:3000",
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties"
        })
@ActiveProfiles("local-demo-admin")
@Import({
    SecurityConfiguration.class,
    CorrelationIdFilter.class,
    LocalDemoAdminSecurityConfigurationTest.ProbeController.class
})
class LocalDemoAdminSecurityConfigurationTest {
    @Autowired private MockMvc mvc;

    @Test
    void allowsAdminAndDemoRoutesWithFixedAdminPrincipalAndIgnoresForgedHeaders() throws Exception {
        mvc.perform(
                        get("/api/v1/admin/users")
                                .header("X-User-Id", "11111111-1111-4111-8111-111111111111")
                                .header("Authorization", "Bearer forged-token"))
                .andExpect(status().isOk())
                .andExpect(
                        header().string(
                                        LocalDemoUserFilter.MODE_HEADER,
                                        LocalDemoAdminFilter.MODE_VALUE))
                .andExpect(header().exists("X-Correlation-Id"))
                .andExpect(content().string(LocalDemoAdminIdentity.USER_ID.toString()));

        mvc.perform(get("/api/v1/projects"))
                .andExpect(status().isOk())
                .andExpect(
                        header().string(
                                        LocalDemoUserFilter.MODE_HEADER,
                                        LocalDemoAdminFilter.MODE_VALUE))
                .andExpect(content().string(LocalDemoAdminIdentity.USER_ID.toString()));
    }

    @Test
    void authRoutesRemainForbiddenInLocalDemoAdminProfile() throws Exception {
        mvc.perform(post("/api/v1/auth/login"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @RestController
    static class ProbeController {
        @GetMapping("/api/v1/admin/users")
        String adminUsers(Authentication authentication) {
            UserIdentity identity = (UserIdentity) authentication.getPrincipal();
            return identity.getUserId().toString();
        }

        @GetMapping("/api/v1/projects")
        String projects(Authentication authentication) {
            UserIdentity identity = (UserIdentity) authentication.getPrincipal();
            return identity.getUserId().toString();
        }

        @PostMapping("/api/v1/auth/login")
        String login() {
            return "blocked";
        }
    }
}
