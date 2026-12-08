package com.contextflow.admin.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.identity.UserIdentity;
import com.contextflow.knowledge.worker.TokenBucketTpmLimiter;
import com.fasterxml.jackson.databind.JsonNode;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(
        properties = {
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties",
            "contextflow.ai.worker.scheduling-enabled=false",
            "contextflow.knowledge.outbox.scheduling-enabled=false"
        })
@AutoConfigureMockMvc
@Testcontainers
class AdminSettingsIntegrationTest {

    private static final String ENDPOINT = "/api/v1/admin/settings";

    private static final String SOFT_CAP_KEY = "max_input_tokens_soft_cap";
    private static final String EXPLICIT_REF_RATIO_KEY = "explicit_ref_cap_ratio";
    private static final String EMBEDDING_TPM_KEY = "embedding_worker_tpm_limit";

    private static final int DEFAULT_TPM = 20_000;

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
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private TokenBucketTpmLimiter tpmLimiter;

    private UUID userId;
    private UUID adminId;

    @BeforeEach
    void prepareDatabase() {
        jdbc.update(
                """
                DELETE FROM contextflow.platform_settings
                WHERE setting_key IN (?, ?, ?)
                """,
                SOFT_CAP_KEY,
                EXPLICIT_REF_RATIO_KEY,
                EMBEDDING_TPM_KEY);

        tpmLimiter.updateTokensPerMinute(DEFAULT_TPM);

        userId = UUID.randomUUID();
        adminId = UUID.randomUUID();

        insertUser(userId, "settings-test-user@example.com", "USER");
        insertUser(adminId, "settings-test-admin@example.com", "ADMIN");
    }

    @AfterEach
    void cleanDatabase() {
        jdbc.update(
                """
                DELETE FROM contextflow.platform_settings
                WHERE setting_key IN (?, ?, ?)
                """,
                SOFT_CAP_KEY,
                EXPLICIT_REF_RATIO_KEY,
                EMBEDDING_TPM_KEY);

        if (tpmLimiter != null) {
            tpmLimiter.updateTokensPerMinute(DEFAULT_TPM);
        }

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

        performAs(userId, "ROLE_ADMIN", get(ENDPOINT))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void adminCanReadAllDefaultSettings() throws Exception {
        var result =
                performAs(adminId, "ROLE_ADMIN", get(ENDPOINT))
                        .andExpect(status().isOk())
                        .andReturn();

        JsonNode body = json.readTree(result.getResponse().getContentAsString());

        assertThat(body.isArray()).isTrue();
        assertThat(body.size()).isEqualTo(3);

        assertSettingValue(body, SOFT_CAP_KEY, "32000");
        assertSettingValue(body, EXPLICIT_REF_RATIO_KEY, "0.30");
        assertSettingValue(body, EMBEDDING_TPM_KEY, "20000");
    }

    @Test
    void adminCanUpdateAllSupportedSettings() throws Exception {
        updateSetting(SOFT_CAP_KEY, "40000");
        updateSetting(EXPLICIT_REF_RATIO_KEY, "0.25");

        var tpmResult =
                performAs(
                                adminId,
                                "ROLE_ADMIN",
                                put(ENDPOINT + "/" + EMBEDDING_TPM_KEY)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"value\":22000}"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.key").value(EMBEDDING_TPM_KEY))
                        .andExpect(jsonPath("$.value").value(22000))
                        .andExpect(jsonPath("$.updatedByUserId").value(adminId.toString()))
                        .andReturn();

        JsonNode tpmBody = json.readTree(tpmResult.getResponse().getContentAsString());

        assertThat(tpmBody.get("value").decimalValue()).isEqualByComparingTo("22000");

        assertDatabaseValue(SOFT_CAP_KEY, "40000");
        assertDatabaseValue(EXPLICIT_REF_RATIO_KEY, "0.25");
        assertDatabaseValue(EMBEDDING_TPM_KEY, "22000");
    }

    @Test
    void adminWithNonAdminSpringAuthorityCanAccessWhenDatabaseRoleIsAdmin() throws Exception {
        performAs(adminId, "ROLE_USER", get(ENDPOINT)).andExpect(status().isOk());
    }

    @Test
    void unsupportedSettingKeyIsRejected() throws Exception {
        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/unsupported_setting")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":100}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidSettingValuesAreRejected() throws Exception {
        rejectValue(SOFT_CAP_KEY, "0");
        rejectValue(SOFT_CAP_KEY, "128001");
        rejectValue(SOFT_CAP_KEY, "32000.5");

        rejectValue(EXPLICIT_REF_RATIO_KEY, "0");
        rejectValue(EXPLICIT_REF_RATIO_KEY, "1.01");

        rejectValue(EMBEDDING_TPM_KEY, "19999");
        rejectValue(EMBEDDING_TPM_KEY, "24001");
        rejectValue(EMBEDDING_TPM_KEY, "22000.5");
    }

    @Test
    void missingSettingValueIsRejected() throws Exception {
        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/" + SOFT_CAP_KEY)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":null}"))
                .andExpect(status().isBadRequest());
    }

    private void updateSetting(String key, String value) throws Exception {
        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/" + key)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":" + value + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.key").value(key))
                .andExpect(jsonPath("$.updatedByUserId").value(adminId.toString()));
    }

    private void rejectValue(String key, String value) throws Exception {
        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/" + key)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"value\":" + value + "}"))
                .andExpect(status().isBadRequest());
    }

    private void assertSettingValue(JsonNode body, String key, String expectedValue) {

        JsonNode setting = null;

        for (JsonNode item : body) {
            if (key.equals(item.path("key").asText())) {
                setting = item.get("value");
                break;
            }
        }

        assertThat(setting).as("Setting %s must exist", key).isNotNull();

        assertThat(setting.decimalValue()).isEqualByComparingTo(expectedValue);
    }

    private void assertDatabaseValue(String key, String expectedValue) {
        String actual =
                jdbc.queryForObject(
                        """
                        SELECT setting_value::text
                        FROM contextflow.platform_settings
                        WHERE setting_key = ?
                        """,
                        String.class,
                        key);

        assertThat(actual).isEqualTo(expectedValue);
    }

    private org.springframework.test.web.servlet.ResultActions performAs(
            UUID id, String authority, MockHttpServletRequestBuilder request) throws Exception {

        var auth =
                UsernamePasswordAuthenticationToken.authenticated(
                        new TestUserIdentity(id),
                        null,
                        List.of(new SimpleGrantedAuthority(authority)));

        return mvc.perform(request.with(authentication(auth)));
    }

    private void insertUser(UUID id, String email, String role) {
        jdbc.update(
                """
                INSERT INTO contextflow.users (id, email, display_name, role, status)
                VALUES (?, ?, ?, ?, 'ACTIVE')
                """,
                id,
                email,
                "Settings Integration Test",
                role);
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
