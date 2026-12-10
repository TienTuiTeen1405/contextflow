package com.contextflow.admin.taskmodel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.identity.UserIdentity;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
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
            "contextflow.ai.worker.scheduling-enabled=false"
        })
@AutoConfigureMockMvc
@Testcontainers
class AdminTaskModelIntegrationTest {

    private static final String ENDPOINT = "/api/v1/admin/task-models";
    private static final String TASK_TYPE = "CHAT_MAIN";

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

    private UUID userId;
    private UUID adminId;
    private RegistrySnapshot originalConfig;

    @BeforeEach
    void prepareDatabase() {
        originalConfig =
                jdbc.queryForObject(
                        """
                        SELECT primary_model,
                               fallback_model,
                               updated_by_user_id,
                               updated_at
                        FROM contextflow.task_model_registry
                        WHERE task_type = ?
                        """,
                        (rs, rowNum) ->
                                new RegistrySnapshot(
                                        rs.getString("primary_model"),
                                        rs.getString("fallback_model"),
                                        rs.getObject("updated_by_user_id", UUID.class),
                                        rs.getTimestamp("updated_at")),
                        TASK_TYPE);

        userId = UUID.randomUUID();
        adminId = UUID.randomUUID();

        insertUser(userId, "task-model-test-user@example.com", "USER");
        insertUser(adminId, "task-model-test-admin@example.com", "ADMIN");
    }

    @AfterEach
    void cleanDatabase() {
        if (originalConfig != null) {
            jdbc.update(
                    """
                    UPDATE contextflow.task_model_registry
                    SET primary_model = ?,
                        fallback_model = ?,
                        updated_by_user_id = ?,
                        updated_at = ?
                    WHERE task_type = ?
                    """,
                    originalConfig.primaryModel(),
                    originalConfig.fallbackModel(),
                    originalConfig.updatedByUserId(),
                    originalConfig.updatedAt(),
                    TASK_TYPE);
        }

        jdbc.update("DELETE FROM contextflow.users WHERE id IN (?, ?)", userId, adminId);
    }

    @Test
    void unauthenticatedAndNonAdminUsersCannotAccessTaskModels() throws Exception {
        mvc.perform(get(ENDPOINT))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        performAs(userId, "ROLE_USER", get(ENDPOINT))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        performAs(userId, "ROLE_ADMIN", get(ENDPOINT))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        performAs(adminId, "ROLE_USER", get(ENDPOINT)).andExpect(status().isOk());
    }

    @Test
    void adminCanReadTaskModelRegistry() throws Exception {
        var result =
                performAs(adminId, "ROLE_ADMIN", get(ENDPOINT))
                        .andExpect(status().isOk())
                        .andReturn();

        JsonNode body = json.readTree(result.getResponse().getContentAsString());

        assertThat(body.isArray()).isTrue();
        assertThat(body.size()).isGreaterThanOrEqualTo(10);
        assertThat(body.toString()).contains("\"taskType\":\"CHAT_MAIN\"");
    }

    @Test
    void adminCanUpdatePrimaryAndFallbackModels() throws Exception {
        String primaryModel = "integration-test-primary-model";
        String fallbackModel = "integration-test-fallback-model";

        var requestBody =
                json.createObjectNode()
                        .put("primaryModel", primaryModel)
                        .put("fallbackModel", fallbackModel);

        var result =
                performAs(
                                adminId,
                                "ROLE_ADMIN",
                                put(ENDPOINT + "/" + TASK_TYPE)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(requestBody.toString()))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.taskType").value(TASK_TYPE))
                        .andExpect(jsonPath("$.primaryModel").value(primaryModel))
                        .andExpect(jsonPath("$.fallbackModel").value(fallbackModel))
                        .andExpect(jsonPath("$.updatedByUserId").value(adminId.toString()))
                        .andReturn();

        assertThat(result.getResponse().getContentAsString()).contains(primaryModel, fallbackModel);

        assertThat(
                        jdbc.queryForObject(
                                """
                                SELECT primary_model
                                FROM contextflow.task_model_registry
                                WHERE task_type = ?
                                """,
                                String.class,
                                TASK_TYPE))
                .isEqualTo(primaryModel);

        assertThat(
                        jdbc.queryForObject(
                                """
                                SELECT fallback_model
                                FROM contextflow.task_model_registry
                                WHERE task_type = ?
                                """,
                                String.class,
                                TASK_TYPE))
                .isEqualTo(fallbackModel);
    }

    @Test
    void adminCanClearFallbackModel() throws Exception {
        var requestBody =
                json.createObjectNode()
                        .put("primaryModel", "integration-test-primary")
                        .putNull("fallbackModel");

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/" + TASK_TYPE)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fallbackModel").value(org.hamcrest.Matchers.nullValue()));

        assertThat(
                        jdbc.queryForObject(
                                """
                                SELECT fallback_model
                                FROM contextflow.task_model_registry
                                WHERE task_type = ?
                                """,
                                String.class,
                                TASK_TYPE))
                .isNull();
    }

    @Test
    void unknownTaskTypeReturnsNotFound() throws Exception {
        var requestBody =
                json.createObjectNode()
                        .put("primaryModel", "integration-test-primary")
                        .put("fallbackModel", "integration-test-fallback");

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/UNKNOWN_TASK_TYPE")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody.toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void blankPrimaryModelIsRejected() throws Exception {
        var requestBody =
                json.createObjectNode()
                        .put("primaryModel", " ")
                        .put("fallbackModel", "integration-test-fallback");

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/" + TASK_TYPE)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody.toString()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void blankFallbackModelIsRejected() throws Exception {
        var requestBody =
                json.createObjectNode()
                        .put("primaryModel", "integration-test-primary")
                        .put("fallbackModel", " ");

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT + "/" + TASK_TYPE)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody.toString()))
                .andExpect(status().isBadRequest());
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
                "Task Model Integration Test",
                role);
    }

    private record RegistrySnapshot(
            String primaryModel, String fallbackModel, UUID updatedByUserId, Timestamp updatedAt) {}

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
