package com.contextflow.admin.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.admin.settings.repository.AdminPlatformSettingsRepository;
import com.contextflow.ai.repository.ChatPrecheckRepository;
import com.contextflow.context.repository.ContextSourceRepository;
import com.contextflow.identity.UserIdentity;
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
class AdminPlatformSettingsIntegrationTest {

    private static final String ENDPOINT = "/api/v1/admin/settings";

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
    @Autowired private ChatPrecheckRepository chatPrecheckRepository;
    @Autowired private ContextSourceRepository contextSourceRepository;
    @Autowired private AdminPlatformSettingsRepository settingsRepository;

    private UUID userId;
    private UUID adminId;

    @BeforeEach
    void prepareDatabase() {
        userId = UUID.randomUUID();
        adminId = UUID.randomUUID();
        insertUser(userId, "settings-user@example.com", "USER");
        insertUser(adminId, "settings-admin@example.com", "ADMIN");
    }

    @AfterEach
    void cleanDatabase() {
        jdbc.update("DELETE FROM contextflow.platform_settings");
        jdbc.update("DELETE FROM contextflow.users WHERE id IN (?, ?)", userId, adminId);
    }

    @Test
    void unauthenticatedAndNonAdminUsersCannotAccessSettings() throws Exception {
        mvc.perform(get(ENDPOINT))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        performAs(userId, "ROLE_USER", get(ENDPOINT))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        performAs(
                        userId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/max_input_tokens_soft_cap")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":16000}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void listsDefaultSettingsAndPersistsUpdatesUsedByDownstreamRepositories() throws Exception {
        performAs(adminId, "ROLE_ADMIN", get(ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].settingKey").value("max_input_tokens_soft_cap"))
                .andExpect(jsonPath("$[0].settingValue").value(32000))
                .andExpect(jsonPath("$[0].configured").value(false))
                .andExpect(jsonPath("$[1].settingKey").value("explicit_ref_cap_ratio"))
                .andExpect(jsonPath("$[1].settingValue").value(0.30))
                .andExpect(jsonPath("$[1].configured").value(false))
                .andExpect(jsonPath("$[2].settingKey").value("embedding_worker_tpm_limit"))
                .andExpect(jsonPath("$[2].settingValue").value(20000))
                .andExpect(jsonPath("$[2].configured").value(false));

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/max_input_tokens_soft_cap")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":48000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settingKey").value("max_input_tokens_soft_cap"))
                .andExpect(jsonPath("$.settingValue").value(48000))
                .andExpect(jsonPath("$.configured").value(true))
                .andExpect(jsonPath("$.updatedByUserId").value(adminId.toString()));

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/explicit_ref_cap_ratio")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":0.45}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settingValue").value(0.45));

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/embedding_worker_tpm_limit")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":20000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settingValue").value(20000));

        assertThat(contextSourceRepository.findConfiguredSoftCapTokens()).contains(48_000);
        assertThat(chatPrecheckRepository.findExplicitRefCapRatio(0.30d)).isEqualTo(0.45d);
        assertThat(settingsRepository.findEmbeddingWorkerTpmLimit()).contains(20_000);
    }

    @Test
    void rejectsUnsupportedKeysAndInvalidValues() throws Exception {
        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/unknown_key")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/explicit_ref_cap_ratio")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/explicit_ref_cap_ratio")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":1.25}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/max_input_tokens_soft_cap")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":-10}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/embedding_worker_tpm_limit")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":\"fast\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/embedding_worker_tpm_limit")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":19999}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/embedding_worker_tpm_limit")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":24001}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/max_input_tokens_soft_cap")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":128001}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/max_input_tokens_soft_cap")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":32000.5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/embedding_worker_tpm_limit")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":22000.5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/explicit_ref_cap_ratio")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":null}"))
                .andExpect(status().isBadRequest());

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/max_input_tokens_soft_cap")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":null}"))
                .andExpect(status().isBadRequest());

        // Reject integer values outside the signed long range.
        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/max_input_tokens_soft_cap")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":9223372036854775808}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/embedding_worker_tpm_limit")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":9223372036854775808}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        // Reject a ratio slightly greater than 1 without floating-point rounding.
        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/explicit_ref_cap_ratio")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":1.0000000000000000000001}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    private void insertUser(UUID id, String email, String role) {
        jdbc.update(
                """
                INSERT INTO contextflow.users (id, email, display_name, role, status)
                VALUES (?, ?, ?, ?, 'ACTIVE')
                """,
                id,
                email,
                "Settings Test",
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
