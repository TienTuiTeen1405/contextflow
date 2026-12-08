package com.contextflow.identity;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.contextflow.identity.demo.LocalDemoIdentity;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(
        properties = {
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties",
            "contextflow.knowledge.outbox.scheduling-enabled=false"
        })
@AutoConfigureMockMvc
@ActiveProfiles("local-demo")
@Testcontainers
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class ProfileAndPersonalIntelligenceIntegrationTest {
    private static final String ME = "/api/v1/me";
    private static final String PERSONAL_INTEL = "/api/v1/me/personal-intelligence";
    private static final String PERSONAL_SKILLS = "/api/v1/me/personal-skills";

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

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    @AfterEach
    void restoreDemoUserAndCleanSkills() {
        jdbc.update("DELETE FROM contextflow.personal_skills");
        jdbc.update("DELETE FROM contextflow.intelligence_templates");
        jdbc.update("DELETE FROM contextflow.users WHERE id <> ?", LocalDemoIdentity.USER_ID);
        jdbc.update(
                """
                UPDATE contextflow.users
                SET email = ?,
                    display_name = ?,
                    password_hash = NULL,
                    role = 'USER',
                    status = 'ACTIVE',
                    theme_preference = 'SYSTEM',
                    personal_intelligence_enabled = true,
                    personal_profile_text = NULL,
                    personal_instructions = NULL
                WHERE id = ?
                """,
                LocalDemoIdentity.EMAIL,
                LocalDemoIdentity.DISPLAY_NAME,
                LocalDemoIdentity.USER_ID);
    }

    @Test
    void getProfileReturnsExactContractNeverLeaksPasswordHashAndHandlesHasLocalPassword()
            throws Exception {
        String body =
                mvc.perform(get(ME))
                        .andExpect(status().isOk())
                        .andExpect(header().exists("X-Correlation-Id"))
                        .andExpect(jsonPath("$.id").value(LocalDemoIdentity.USER_ID.toString()))
                        .andExpect(jsonPath("$.email").value(LocalDemoIdentity.EMAIL))
                        .andExpect(jsonPath("$.displayName").value(LocalDemoIdentity.DISPLAY_NAME))
                        .andExpect(jsonPath("$.role").value("USER"))
                        .andExpect(jsonPath("$.status").value("ACTIVE"))
                        .andExpect(jsonPath("$.themePreference").value("SYSTEM"))
                        .andExpect(jsonPath("$.hasLocalPassword").value(false))
                        .andExpect(jsonPath("$.personalIntelligenceEnabled").value(true))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        assertFalse(body.contains("passwordHash"));
        assertFalse(body.contains("password_hash"));

        String sentinelHash = "$2a$12$neverLeakSecretPasswordHashSentinel";
        jdbc.update(
                "UPDATE contextflow.users SET password_hash = ? WHERE id = ?",
                sentinelHash,
                LocalDemoIdentity.USER_ID);

        String bodyWithPassword =
                mvc.perform(get(ME))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.hasLocalPassword").value(true))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        assertFalse(bodyWithPassword.contains(sentinelHash));
        assertFalse(bodyWithPassword.contains("passwordHash"));
    }

    @Test
    void patchProfileTrimsDisplayNameUpdatesThemeAndRejectsInvalidPayloads() throws Exception {
        mvc.perform(
                        jsonBody(
                                patch(ME),
                                """
                                {"displayName":"  Người dùng demo  ","themePreference":"DARK"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Người dùng demo"))
                .andExpect(jsonPath("$.themePreference").value("DARK"));

        Map<String, Object> dbRow =
                jdbc.queryForMap(
                        "SELECT display_name, theme_preference FROM contextflow.users WHERE id = ?",
                        LocalDemoIdentity.USER_ID);
        assertEquals("Người dùng demo", dbRow.get("display_name"));
        assertEquals("DARK", dbRow.get("theme_preference"));

        for (String invalidPayload :
                List.of(
                        "{}",
                        "{\"displayName\":\"   \"}",
                        "{\"displayName\":null,\"themePreference\":\"LIGHT\"}",
                        "{\"themePreference\":null}",
                        "{\"themePreference\":0}",
                        "{\"themePreference\":\"dark\"}",
                        "{\"role\":\"ADMIN\"}",
                        "{\"status\":\"DISABLED\"}",
                        "{\"email\":\"hacker@contextflow.local\"}")) {
            mvc.perform(jsonBody(patch(ME), invalidPayload))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }
    }

    @Test
    void disabledAccountReturns403AccountDisabledAcrossProfileAndPersonalIntelligenceEndpoints()
            throws Exception {
        UUID skillId = UUID.randomUUID();
        jdbc.update(
                "UPDATE contextflow.users SET status = 'DISABLED' WHERE id = ?",
                LocalDemoIdentity.USER_ID);

        for (MockHttpServletRequestBuilder request :
                List.of(
                        get(ME),
                        jsonBody(patch(ME), "{\"displayName\":\"Valid\"}"),
                        get(PERSONAL_INTEL),
                        jsonBody(put(PERSONAL_INTEL), "{\"personalIntelligenceEnabled\":false}"),
                        jsonBody(
                                post(PERSONAL_SKILLS),
                                "{\"name\":\"Skill\",\"content\":\"Prompt\"}"),
                        jsonBody(patch(PERSONAL_SKILLS + "/" + skillId), "{\"name\":\"Updated\"}"),
                        delete(PERSONAL_SKILLS + "/" + skillId))) {
            mvc.perform(request)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("ACCOUNT_DISABLED"));
        }
    }

    @Test
    void personalIntelligencePutPreservesSkillsAndDistinguishesOmittedVsNullTexts()
            throws Exception {
        String createdBody =
                mvc.perform(
                                jsonBody(
                                        post(PERSONAL_SKILLS),
                                        """
                                        {"name":"Ngắn gọn","content":"Trả lời trực diện."}
                                        """))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        String skillId = json.readTree(createdBody).get("id").asText();

        mvc.perform(
                        jsonBody(
                                put(PERSONAL_INTEL),
                                """
                                {
                                  "personalIntelligenceEnabled": true,
                                  "personalProfileText": "Backend engineer Java/Spring",
                                  "personalInstructions": "Luôn giải thích rõ lý do kỹ thuật."
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.personalIntelligenceEnabled").value(true))
                .andExpect(jsonPath("$.personalProfileText").value("Backend engineer Java/Spring"))
                .andExpect(
                        jsonPath("$.personalInstructions")
                                .value("Luôn giải thích rõ lý do kỹ thuật."))
                .andExpect(jsonPath("$.personalSkills.length()").value(1))
                .andExpect(jsonPath("$.personalSkills[0].id").value(skillId));

        // Toggle switch only: omitted personalProfileText and personalInstructions must be
        // preserved
        mvc.perform(
                        jsonBody(
                                put(PERSONAL_INTEL),
                                """
                                {"personalIntelligenceEnabled": false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.personalIntelligenceEnabled").value(false))
                .andExpect(jsonPath("$.personalProfileText").value("Backend engineer Java/Spring"))
                .andExpect(
                        jsonPath("$.personalInstructions")
                                .value("Luôn giải thích rõ lý do kỹ thuật."))
                .andExpect(jsonPath("$.personalSkills.length()").value(1));

        // Explicit nulls must clear the text fields while preserving skills
        mvc.perform(
                        jsonBody(
                                put(PERSONAL_INTEL),
                                """
                                {
                                  "personalIntelligenceEnabled": true,
                                  "personalProfileText": null,
                                  "personalInstructions": null
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.personalIntelligenceEnabled").value(true))
                .andExpect(jsonPath("$.personalProfileText").value((Object) null))
                .andExpect(jsonPath("$.personalInstructions").value((Object) null))
                .andExpect(jsonPath("$.personalSkills.length()").value(1));

        for (String invalidPayload :
                List.of("{}", "{\"personalIntelligenceEnabled\":null}", "{\"extra\":true}")) {
            mvc.perform(jsonBody(put(PERSONAL_INTEL), invalidPayload))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }
    }

    @Test
    void personalSkillsCrudSerializesIsEnabledClearsDescriptionOrdersByPriorityAndIsolatesUsers()
            throws Exception {
        String secondBody =
                mvc.perform(
                                jsonBody(
                                        post(PERSONAL_SKILLS),
                                        """
                                        {"name":"  Skill B  ","content":"Content B"}
                                        """))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.name").value("Skill B"))
                        .andExpect(jsonPath("$.priority").value(100))
                        .andExpect(jsonPath("$.isEnabled").value(true))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        JsonNode secondJson = json.readTree(secondBody);
        assertFalse(secondJson.has("enabled"), "Must serialize isEnabled instead of enabled");
        UUID skillBId = UUID.fromString(secondJson.get("id").asText());

        String firstBody =
                mvc.perform(
                                jsonBody(
                                        post(PERSONAL_SKILLS),
                                        """
                                        {
                                          "name": "Skill A",
                                          "description": "Mô tả ban đầu",
                                          "content": "Content A",
                                          "priority": 10,
                                          "isEnabled": false
                                        }
                                        """))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.priority").value(10))
                        .andExpect(jsonPath("$.isEnabled").value(false))
                        .andExpect(jsonPath("$.description").value("Mô tả ban đầu"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        UUID skillAId = UUID.fromString(json.readTree(firstBody).get("id").asText());

        // Ordered by priority ASC, id ASC
        mvc.perform(get(PERSONAL_INTEL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.personalSkills.length()").value(2))
                .andExpect(jsonPath("$.personalSkills[0].id").value(skillAId.toString()))
                .andExpect(jsonPath("$.personalSkills[0].isEnabled").value(false))
                .andExpect(jsonPath("$.personalSkills[1].id").value(skillBId.toString()))
                .andExpect(jsonPath("$.personalSkills[1].isEnabled").value(true));

        // Clear description explicitly with {"description": null}
        mvc.perform(jsonBody(patch(PERSONAL_SKILLS + "/" + skillAId), "{\"description\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value((Object) null));
        assertNull(
                jdbc.queryForObject(
                        "SELECT description FROM contextflow.personal_skills WHERE id = ?",
                        String.class,
                        skillAId));

        // Update priority=0 & isEnabled=true (contract fixture shape)
        mvc.perform(
                        jsonBody(
                                patch(PERSONAL_SKILLS + "/" + skillAId),
                                "{\"priority\":0,\"isEnabled\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value(0))
                .andExpect(jsonPath("$.isEnabled").value(true));

        // Validation guards on POST and PATCH
        for (String invalidCreate :
                List.of(
                        "{}",
                        "{\"name\":\"   \",\"content\":\"C\"}",
                        "{\"name\":\"S\",\"content\":\"   \"}",
                        "{\"name\":\"S\",\"content\":\"C\",\"priority\":-1}",
                        "{\"name\":\"S\",\"content\":\"C\",\"priority\":-0.5}",
                        "{\"name\":\"S\",\"content\":\"C\",\"priority\":null}",
                        "{\"name\":\"S\",\"content\":\"C\",\"isEnabled\":null}",
                        "{\"name\":\"S\",\"content\":\"C\",\"sourceTemplateId\":\""
                                + UUID.randomUUID()
                                + "\"}")) {
            mvc.perform(jsonBody(post(PERSONAL_SKILLS), invalidCreate))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }

        for (String invalidPatch :
                List.of(
                        "{}",
                        "{\"name\":null}",
                        "{\"name\":\"   \"}",
                        "{\"content\":null}",
                        "{\"content\":\"   \"}",
                        "{\"priority\":null}",
                        "{\"priority\":-1}",
                        "{\"priority\":-0.5}",
                        "{\"isEnabled\":null}",
                        "{\"sourceTemplateId\":null,\"name\":\"X\"}")) {
            mvc.perform(jsonBody(patch(PERSONAL_SKILLS + "/" + skillAId), invalidPatch))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }

        mvc.perform(jsonBody(patch(PERSONAL_SKILLS + "/not-a-uuid"), "{\"name\":\"X\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        // Strict user_id isolation: foreign skill cannot be read, modified, or deleted
        UUID foreignUserId = UUID.randomUUID();
        UUID foreignSkillId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.users (id, email, display_name) VALUES (?, ?, 'Other User')",
                foreignUserId,
                "other-" + foreignUserId + "@contextflow.local");
        jdbc.update(
                """
                INSERT INTO contextflow.personal_skills (id, user_id, name, content)
                VALUES (?, ?, 'Foreign skill', 'Private prompt')
                """,
                foreignSkillId,
                foreignUserId);

        mvc.perform(get(PERSONAL_INTEL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.personalSkills.length()").value(2));

        mvc.perform(
                        jsonBody(
                                patch(PERSONAL_SKILLS + "/" + foreignSkillId),
                                "{\"name\":\"Hijack\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
        mvc.perform(delete(PERSONAL_SKILLS + "/" + foreignSkillId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
        assertEquals(
                "Foreign skill",
                jdbc.queryForObject(
                        "SELECT name FROM contextflow.personal_skills WHERE id = ?",
                        String.class,
                        foreignSkillId));

        // Delete own skill twice -> 204 then 404
        mvc.perform(delete(PERSONAL_SKILLS + "/" + skillBId)).andExpect(status().isNoContent());
        mvc.perform(delete(PERSONAL_SKILLS + "/" + skillBId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void createPersonalSkillSupportsCopyOnCreateFromProjectSkillTemplate() throws Exception {
        UUID skillTemplateId = UUID.randomUUID();
        UUID personaTemplateId = UUID.randomUUID();
        UUID ruleTemplateId = UUID.randomUUID();

        jdbc.update(
                """
                INSERT INTO contextflow.intelligence_templates (
                    id, template_type, name, description, content, default_enforcement_level
                )
                VALUES
                    (?, 'PROJECT_SKILL', 'Review Checklist', 'Template description', 'Check edge cases and tests.', NULL),
                    (?, 'PERSONA', 'Architect', NULL, 'Focus on design.', NULL),
                    (?, 'PROJECT_RULE', 'Strict Rule', NULL, 'Never leak keys.', 'MANDATORY')
                """,
                skillTemplateId,
                personaTemplateId,
                ruleTemplateId);

        // Copy directly with only sourceTemplateId
        String copiedBody =
                mvc.perform(
                                jsonBody(
                                        post(PERSONAL_SKILLS),
                                        "{\"sourceTemplateId\":\"" + skillTemplateId + "\"}"))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.name").value("Review Checklist"))
                        .andExpect(jsonPath("$.description").value("Template description"))
                        .andExpect(jsonPath("$.content").value("Check edge cases and tests."))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        String copiedId = json.readTree(copiedBody).get("id").asText();

        // Copy with custom overrides
        String customizedBody =
                mvc.perform(
                                jsonBody(
                                        post(PERSONAL_SKILLS),
                                        """
                                        {
                                          "sourceTemplateId": "%s",
                                          "name": "My Custom Review",
                                          "description": null,
                                          "priority": 10
                                        }
                                        """
                                                .formatted(skillTemplateId)))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.name").value("My Custom Review"))
                        .andExpect(
                                jsonPath("$.description").value(org.hamcrest.Matchers.nullValue()))
                        .andExpect(jsonPath("$.content").value("Check edge cases and tests."))
                        .andExpect(jsonPath("$.priority").value(10))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        String customizedId = json.readTree(customizedBody).get("id").asText();

        // Mutating or deleting source template leaves existing personal skill copies unchanged
        jdbc.update(
                "UPDATE contextflow.intelligence_templates SET name = 'Changed', content = 'Changed' WHERE id = ?",
                skillTemplateId);
        jdbc.update("DELETE FROM contextflow.intelligence_templates WHERE id = ?", skillTemplateId);

        mvc.perform(get(PERSONAL_INTEL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.personalSkills.length()").value(2))
                .andExpect(jsonPath("$.personalSkills[0].id").value(customizedId))
                .andExpect(jsonPath("$.personalSkills[0].name").value("My Custom Review"))
                .andExpect(
                        jsonPath("$.personalSkills[0].content")
                                .value("Check edge cases and tests."))
                .andExpect(jsonPath("$.personalSkills[1].id").value(copiedId))
                .andExpect(jsonPath("$.personalSkills[1].name").value("Review Checklist"))
                .andExpect(
                        jsonPath("$.personalSkills[1].description").value("Template description"));

        // Reject PERSONA or PROJECT_RULE templates as sourceTemplateId
        for (UUID invalidTypeId : List.of(personaTemplateId, ruleTemplateId)) {
            mvc.perform(
                            jsonBody(
                                    post(PERSONAL_SKILLS),
                                    "{\"sourceTemplateId\":\"" + invalidTypeId + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }
    }

    private static MockHttpServletRequestBuilder jsonBody(
            MockHttpServletRequestBuilder builder, String body) {
        return builder.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
