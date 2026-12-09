package com.contextflow.admin.prompt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.admin.prompt.repository.PromptTemplateRepository;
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
class AdminPromptTemplateIntegrationTest {

    private static final String ENDPOINT = "/api/v1/admin/prompt-templates";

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
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PromptTemplateRepository promptTemplateRepository;

    private UUID userId;
    private UUID adminId;

    @BeforeEach
    void prepareDatabase() {
        userId = UUID.randomUUID();
        adminId = UUID.randomUUID();
        insertUser(userId, "prompt-user@example.com", "USER");
        insertUser(adminId, "prompt-admin@example.com", "ADMIN");
    }

    @AfterEach
    void cleanDatabase() {
        jdbc.update("DELETE FROM contextflow.prompt_templates");
        jdbc.update("DELETE FROM contextflow.users WHERE id IN (?, ?)", userId, adminId);
    }

    @Test
    void unauthenticatedAndNonAdminUsersCannotAccessPromptTemplates() throws Exception {
        mvc.perform(get(ENDPOINT))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        performAs(userId, "ROLE_USER", get(ENDPOINT))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        performAs(
                        userId,
                        "ROLE_USER",
                        post(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "taskType": "CHAT_MAIN",
                                          "name": "Unauthorized Prompt",
                                          "templateBody": "Should be forbidden"
                                        }
                                        """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        performAs(userId, "ROLE_USER", post(ENDPOINT + "/" + UUID.randomUUID() + "/activate"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void createsVersionsActivatesRollsBackAndFiltersSafely() throws Exception {
        // v1 for CHAT_MAIN (inactive by default)
        MvcResult v1Res =
                performAs(
                                adminId,
                                "ROLE_ADMIN",
                                post(ENDPOINT)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {
                                                  "taskType": "CHAT_MAIN",
                                                  "name": "Chat Main Base",
                                                  "templateBody": "Prompt body v1"
                                                }
                                                """))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.taskType").value("CHAT_MAIN"))
                        .andExpect(jsonPath("$.version").value(1))
                        .andExpect(jsonPath("$.isActive").value(false))
                        .andReturn();
        String v1Id =
                objectMapper.readTree(v1Res.getResponse().getContentAsString()).get("id").asText();

        assertThat(promptTemplateRepository.findActiveTemplateBody("CHAT_MAIN")).isEmpty();

        // v2 for CHAT_MAIN starts inactive, then activate it
        MvcResult v2Res =
                performAs(
                                adminId,
                                "ROLE_ADMIN",
                                post(ENDPOINT)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {
                                                  "taskType": "CHAT_MAIN",
                                                  "name": "Chat Main Strict",
                                                  "templateBody": "Prompt body v2"
                                                }
                                                """))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.version").value(2))
                        .andExpect(jsonPath("$.isActive").value(false))
                        .andReturn();
        String v2Id =
                objectMapper.readTree(v2Res.getResponse().getContentAsString()).get("id").asText();

        performAs(adminId, "ROLE_ADMIN", post(ENDPOINT + "/" + v2Id + "/activate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2))
                .andExpect(jsonPath("$.isActive").value(true));

        assertThat(promptTemplateRepository.findActiveTemplateBody("CHAT_MAIN"))
                .contains("Prompt body v2");

        // v3 for CHAT_MAIN starts inactive and leaves v2 active
        MvcResult v3Res =
                performAs(
                                adminId,
                                "ROLE_ADMIN",
                                post(ENDPOINT)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {
                                                  "taskType": "CHAT_MAIN",
                                                  "name": "Chat Main Draft",
                                                  "templateBody": "Prompt body v3"
                                                }
                                                """))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.version").value(3))
                        .andExpect(jsonPath("$.isActive").value(false))
                        .andReturn();
        String v3Id =
                objectMapper.readTree(v3Res.getResponse().getContentAsString()).get("id").asText();

        assertThat(promptTemplateRepository.findActiveTemplateBody("CHAT_MAIN"))
                .contains("Prompt body v2");

        // Activate v3 -> v2 automatically deactivated
        performAs(adminId, "ROLE_ADMIN", post(ENDPOINT + "/" + v3Id + "/activate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(3))
                .andExpect(jsonPath("$.isActive").value(true));

        performAs(adminId, "ROLE_ADMIN", get(ENDPOINT + "?taskType=CHAT_MAIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].version").value(3))
                .andExpect(jsonPath("$[0].isActive").value(true))
                .andExpect(jsonPath("$[1].id").value(v2Id))
                .andExpect(jsonPath("$[1].isActive").value(false))
                .andExpect(jsonPath("$[2].version").value(1));

        assertThat(promptTemplateRepository.findActiveTemplateBody("CHAT_MAIN"))
                .contains("Prompt body v3");

        // Re-activating already active v3 is idempotent
        performAs(adminId, "ROLE_ADMIN", post(ENDPOINT + "/" + v3Id + "/activate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isActive").value(true));

        // Rollback to v1
        performAs(adminId, "ROLE_ADMIN", post(ENDPOINT + "/" + v1Id + "/activate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.isActive").value(true));

        assertThat(promptTemplateRepository.findActiveTemplateBody("CHAT_MAIN"))
                .contains("Prompt body v1");

        // Independent taskType (MAIN_STAGE_CONDENSATION)
        MvcResult condenseRes =
                performAs(
                                adminId,
                                "ROLE_ADMIN",
                                post(ENDPOINT)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {
                                                  "taskType": "MAIN_STAGE_CONDENSATION",
                                                  "name": "Deletion Condensation v1",
                                                  "templateBody": "Condense stage turns accurately."
                                                }
                                                """))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.taskType").value("MAIN_STAGE_CONDENSATION"))
                        .andExpect(jsonPath("$.version").value(1))
                        .andExpect(jsonPath("$.isActive").value(false))
                        .andReturn();
        String condenseId =
                objectMapper
                        .readTree(condenseRes.getResponse().getContentAsString())
                        .get("id")
                        .asText();

        performAs(adminId, "ROLE_ADMIN", post(ENDPOINT + "/" + condenseId + "/activate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isActive").value(true));

        performAs(adminId, "ROLE_ADMIN", get(ENDPOINT + "?taskType=MAIN_STAGE_CONDENSATION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].isActive").value(true));
    }

    @Test
    void rejectsEmbeddingTasksBlankFieldsAndMissingIds() throws Exception {
        for (String unsupportedTask :
                List.of("KB_CHUNK_EMBEDDING", "QUERY_EMBEDDING", "UNKNOWN_TASK")) {
            performAs(
                            adminId,
                            "ROLE_ADMIN",
                            post(ENDPOINT)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(
                                            """
                                            {
                                              "taskType": "%s",
                                              "name": "Invalid Task",
                                              "templateBody": "Should fail"
                                            }
                                            """
                                                    .formatted(unsupportedTask)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        post(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "taskType": "CHAT_MAIN",
                                          "name": "   ",
                                          "templateBody": "Body"
                                        }
                                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        post(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "taskType": "CHAT_MAIN",
                                          "name": "Valid Name",
                                          "templateBody": "   "
                                        }
                                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        UUID missingId = UUID.randomUUID();
        performAs(adminId, "ROLE_ADMIN", post(ENDPOINT + "/" + missingId + "/activate"))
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
                "Prompt Test",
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
