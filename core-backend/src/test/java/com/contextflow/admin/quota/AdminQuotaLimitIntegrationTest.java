package com.contextflow.admin.quota;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.ai.usage.UsageSummaryRepository;
import com.contextflow.identity.UserIdentity;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(
        properties = {
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties",
            "contextflow.ai.worker.scheduling-enabled=false",
            "contextflow.admin.kek-rotation.scheduling-enabled=false"
        })
@AutoConfigureMockMvc
@Testcontainers
class AdminQuotaLimitIntegrationTest {

    private static final String ENDPOINT = "/api/v1/admin/quota-limits";

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>(
                    DockerImageName.parse("pgvector/pgvector:0.8.1-pg16")
                            .asCompatibleSubstituteFor("postgres"));

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        properties.add("spring.datasource.username", POSTGRES::getUsername);
        properties.add("spring.datasource.password", POSTGRES::getPassword);
        properties.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        properties.add("spring.flyway.user", POSTGRES::getUsername);
        properties.add("spring.flyway.password", POSTGRES::getPassword);
    }

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UsageSummaryRepository usageSummaryRepository;
    @Autowired private ObjectMapper objectMapper;

    private UUID userId;
    private UUID adminId;
    private UUID projectId;

    @BeforeEach
    void prepareDatabase() {
        userId = UUID.randomUUID();
        adminId = UUID.randomUUID();
        projectId = UUID.randomUUID();
        insertUser(userId, "quota-user@example.com", "USER");
        insertUser(adminId, "quota-admin@example.com", "ADMIN");
        jdbc.update(
                """
                INSERT INTO contextflow.projects (id, owner_user_id, name, status)
                VALUES (?, ?, 'Quota Test Project', 'ACTIVE')
                """,
                projectId,
                userId);
    }

    @AfterEach
    void cleanDatabase() {
        jdbc.update("DELETE FROM contextflow.usage_quota_limits");
        jdbc.update("DELETE FROM contextflow.projects WHERE id = ?", projectId);
        jdbc.update("DELETE FROM contextflow.users WHERE id IN (?, ?)", userId, adminId);
    }

    @Test
    void unauthenticatedAndNonAdminUsersCannotAccessQuotaLimits() throws Exception {
        mvc.perform(get(ENDPOINT))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        performAs(userId, "ROLE_USER", get(ENDPOINT))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void upsertsFiltersAndDeletesAcrossAllThreeScopes() throws Exception {
        // GLOBAL_DEFAULT
        MvcResult globalRes =
                performAs(
                                adminId,
                                "ROLE_ADMIN",
                                put(ENDPOINT)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {
                                                  "scopeType": "GLOBAL_DEFAULT",
                                                  "maxMonthlyTokens": 500000,
                                                  "maxProjectRules": 20,
                                                  "maxProjectSkills": 15,
                                                  "maxStorageBytes": 104857600
                                                }
                                                """))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.scopeType").value("GLOBAL_DEFAULT"))
                        .andExpect(jsonPath("$.maxMonthlyTokens").value(500000))
                        .andReturn();
        String globalId =
                objectMapper
                        .readTree(globalRes.getResponse().getContentAsString())
                        .get("id")
                        .asText();

        assertThat(usageSummaryRepository.findEffectiveMonthlyTokenLimit(userId))
                .contains(500_000L);

        // Upsert GLOBAL_DEFAULT again updates the same row (NULLS NOT DISTINCT)
        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "scopeType": "GLOBAL_DEFAULT",
                                          "maxMonthlyTokens": 600000
                                        }
                                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(globalId))
                .andExpect(jsonPath("$.maxMonthlyTokens").value(600000));

        // USER scope overrides GLOBAL_DEFAULT
        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "scopeType": "USER",
                                          "scopeId": "%s",
                                          "maxMonthlyTokens": 1200000
                                        }
                                        """
                                                .formatted(userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scopeType").value("USER"))
                .andExpect(jsonPath("$.scopeId").value(userId.toString()));

        assertThat(usageSummaryRepository.findEffectiveMonthlyTokenLimit(userId))
                .contains(1_200_000L);

        // PROJECT scope
        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "scopeType": "PROJECT",
                                          "scopeId": "%s",
                                          "maxProjectRules": 30,
                                          "maxProjectSkills": 25,
                                          "maxStorageBytes": 209715200
                                        }
                                        """
                                                .formatted(projectId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scopeType").value("PROJECT"))
                .andExpect(jsonPath("$.maxProjectRules").value(30));

        performAs(adminId, "ROLE_ADMIN", get(ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        performAs(adminId, "ROLE_ADMIN", get(ENDPOINT + "?scopeType=USER&scopeId=" + userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].maxMonthlyTokens").value(1200000));

        performAs(adminId, "ROLE_ADMIN", delete(ENDPOINT + "/" + globalId))
                .andExpect(status().isNoContent());

        performAs(adminId, "ROLE_ADMIN", delete(ENDPOINT + "/" + globalId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void rejectsInvalidScopesValuesAndMissingTargets() throws Exception {
        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "scopeType": "GLOBAL_DEFAULT",
                                          "scopeId": "%s",
                                          "maxMonthlyTokens": 1000
                                        }
                                        """
                                                .formatted(userId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "scopeType": "USER",
                                          "maxMonthlyTokens": 1000
                                        }
                                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "scopeType": "USER",
                                          "scopeId": "%s",
                                          "maxMonthlyTokens": -1
                                        }
                                        """
                                                .formatted(userId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "scopeType": "PROJECT",
                                          "scopeId": "%s",
                                          "maxProjectRules": 10
                                        }
                                        """
                                                .formatted(UUID.randomUUID())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
    }

    private void insertUser(UUID id, String email, String role) {
        jdbc.update(
                """
                INSERT INTO contextflow.users (id, email, display_name, role, status)
                VALUES (?, ?, ?, ?, 'ACTIVE')
                """,
                id,
                email,
                "Quota Test",
                role);
    }

    private ResultActions performAs(
            UUID id, String authority, MockHttpServletRequestBuilder request) throws Exception {
        var authentication =
                UsernamePasswordAuthenticationToken.authenticated(
                        new TestUserIdentity(id),
                        null,
                        List.of(new SimpleGrantedAuthority(authority)));
        return mvc.perform(request.with(authentication(authentication)));
    }

    private static final class TestUserIdentity implements UserIdentity {
        private final UUID userId;

        private TestUserIdentity(UUID userId) {
            this.userId = userId;
        }

        @Override
        public UUID getUserId() {
            return userId;
        }
    }
}
