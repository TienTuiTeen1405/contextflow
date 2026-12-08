package com.contextflow.admin.template;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.identity.UserIdentity;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import org.hamcrest.Matchers;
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
class AdminTemplateIntegrationTest {

    private static final String ENDPOINT = "/api/v1/admin/templates";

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

    private UUID userId;
    private UUID adminId;

    @BeforeEach
    void prepareDatabase() {
        userId = UUID.randomUUID();
        adminId = UUID.randomUUID();
        insertUser(userId, "template-user@example.com", "USER");
        insertUser(adminId, "template-admin@example.com", "ADMIN");
    }

    @AfterEach
    void cleanDatabase() {
        jdbc.update("DELETE FROM contextflow.intelligence_templates");
        jdbc.update("DELETE FROM contextflow.users WHERE id IN (?, ?)", userId, adminId);
    }

    @Test
    void unauthenticatedAndNonAdminUsersCannotAccessAdminTemplates() throws Exception {
        mvc.perform(get(ENDPOINT))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        performAs(userId, "ROLE_USER", get(ENDPOINT))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void fullCrudLifecycleAcrossAllThreeTemplateTypes() throws Exception {
        // PERSONA
        MvcResult personaRes =
                performAs(
                                adminId,
                                "ROLE_ADMIN",
                                post(ENDPOINT)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {
                                                  "templateType": "PERSONA",
                                                  "name": "Senior Architect",
                                                  "description": "Architecture guidance",
                                                  "content": "Respond with trade-offs and concise steps."
                                                }
                                                """))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.templateType").value("PERSONA"))
                        .andExpect(jsonPath("$.name").value("Senior Architect"))
                        .andExpect(
                                jsonPath("$.defaultEnforcementLevel").value(Matchers.nullValue()))
                        .andReturn();
        String personaId =
                objectMapper
                        .readTree(personaRes.getResponse().getContentAsString())
                        .get("id")
                        .asText();

        // PROJECT_RULE
        MvcResult ruleRes =
                performAs(
                                adminId,
                                "ROLE_ADMIN",
                                post(ENDPOINT)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {
                                                  "templateType": "PROJECT_RULE",
                                                  "name": "No Secret Leak",
                                                  "description": "Guardrail rule",
                                                  "content": "Never print raw API keys.",
                                                  "defaultEnforcementLevel": "MANDATORY"
                                                }
                                                """))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.templateType").value("PROJECT_RULE"))
                        .andExpect(jsonPath("$.defaultEnforcementLevel").value("MANDATORY"))
                        .andReturn();
        String ruleId =
                objectMapper
                        .readTree(ruleRes.getResponse().getContentAsString())
                        .get("id")
                        .asText();

        // PROJECT_SKILL
        MvcResult skillRes =
                performAs(
                                adminId,
                                "ROLE_ADMIN",
                                post(ENDPOINT)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {
                                                  "templateType": "PROJECT_SKILL",
                                                  "name": "PR Review Checklist",
                                                  "content": "Verify tests, security, and edge cases."
                                                }
                                                """))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.templateType").value("PROJECT_SKILL"))
                        .andExpect(jsonPath("$.description").value(Matchers.nullValue()))
                        .andReturn();
        String skillId =
                objectMapper
                        .readTree(skillRes.getResponse().getContentAsString())
                        .get("id")
                        .asText();

        // List all and filter
        performAs(adminId, "ROLE_ADMIN", get(ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        performAs(adminId, "ROLE_ADMIN", get(ENDPOINT + "?templateType=PROJECT_RULE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(ruleId));

        performAs(adminId, "ROLE_ADMIN", get(ENDPOINT + "/" + personaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Senior Architect"));

        // Patch name, enforcement level, and clear description with explicit null
        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        patch(ENDPOINT + "/" + ruleId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "name": "Updated No Secret Leak",
                                          "description": null,
                                          "content": "Mask all secrets in logs and responses.",
                                          "defaultEnforcementLevel": "OVERRIDABLE"
                                        }
                                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated No Secret Leak"))
                .andExpect(jsonPath("$.description").value(Matchers.nullValue()))
                .andExpect(jsonPath("$.content").value("Mask all secrets in logs and responses."))
                .andExpect(jsonPath("$.defaultEnforcementLevel").value("OVERRIDABLE"));

        // Delete and verify 404 afterwards
        performAs(adminId, "ROLE_ADMIN", delete(ENDPOINT + "/" + skillId))
                .andExpect(status().isNoContent());

        performAs(adminId, "ROLE_ADMIN", get(ENDPOINT + "/" + skillId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));

        performAs(adminId, "ROLE_ADMIN", delete(ENDPOINT + "/" + skillId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void rejectsInvalidEnforcementLevelBlankFieldsAndEmptyPatch() throws Exception {
        // PROJECT_RULE missing defaultEnforcementLevel
        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        post(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "templateType": "PROJECT_RULE",
                                          "name": "Missing Level",
                                          "content": "Content"
                                        }
                                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        // PERSONA / PROJECT_SKILL with non-null defaultEnforcementLevel
        for (String type : List.of("PERSONA", "PROJECT_SKILL")) {
            performAs(
                            adminId,
                            "ROLE_ADMIN",
                            post(ENDPOINT)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(
                                            """
                                            {
                                              "templateType": "%s",
                                              "name": "Bad Level",
                                              "content": "Content",
                                              "defaultEnforcementLevel": "MANDATORY"
                                            }
                                            """
                                                    .formatted(type)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }

        // Blank name / content
        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        post(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "templateType": "PERSONA",
                                          "name": "   ",
                                          "content": "Content"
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
                                          "templateType": "PERSONA",
                                          "name": "Valid Name",
                                          "content": "   "
                                        }
                                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        // Create valid PERSONA to test PATCH validations
        MvcResult created =
                performAs(
                                adminId,
                                "ROLE_ADMIN",
                                post(ENDPOINT)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {
                                                  "templateType": "PERSONA",
                                                  "name": "Persona Validation Probe",
                                                  "content": "Initial content"
                                                }
                                                """))
                        .andExpect(status().isCreated())
                        .andReturn();
        String personaId =
                objectMapper
                        .readTree(created.getResponse().getContentAsString())
                        .get("id")
                        .asText();

        // Empty PATCH {}
        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        patch(ENDPOINT + "/" + personaId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        // Setting defaultEnforcementLevel on PERSONA via PATCH
        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        patch(ENDPOINT + "/" + personaId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"defaultEnforcementLevel\":\"MANDATORY\"}"))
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
                "Template Test",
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
