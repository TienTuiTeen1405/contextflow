package com.contextflow.identity;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.contextflow.common.api.CorrelationIdFilter;
import com.contextflow.common.config.SecurityConfiguration;
import com.contextflow.identity.controller.PersonalIntelligenceController;
import com.contextflow.identity.controller.ProfileController;
import com.contextflow.identity.service.PersonalSkillService;
import com.contextflow.identity.service.ProfileService;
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
        controllers = {ProfileController.class, PersonalIntelligenceController.class},
        properties = "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties")
@Import({SecurityConfiguration.class, CorrelationIdFilter.class})
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class IdentityDefaultSecurityTest {
    private static final String ME = "/api/v1/me";
    private final MockMvc mvc;

    @MockitoBean private ProfileService profileService;
    @MockitoBean private PersonalSkillService personalSkillService;

    @Test
    void defaultProfileDeniesAllProfileAndPersonalIntelligenceRoutes() throws Exception {
        UUID skillId = UUID.randomUUID();
        for (var request :
                List.of(
                        get(ME),
                        patch(ME),
                        get(ME + "/personal-intelligence"),
                        put(ME + "/personal-intelligence"),
                        post(ME + "/personal-skills"),
                        patch(ME + "/personal-skills/" + skillId),
                        delete(ME + "/personal-skills/" + skillId))) {
            mvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().exists("X-Correlation-Id"))
                    .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
        }
        verifyNoInteractions(profileService, personalSkillService);
    }
}
