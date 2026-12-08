package com.contextflow.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.identity.demo.LocalDemoIdentity;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.ServletException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(properties = "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties")
@AutoConfigureMockMvc
@ActiveProfiles("local-demo")
@Testcontainers
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class ProjectCrudIntegrationTest {
    private static final String PROJECTS = "/api/v1/projects";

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

    @Test
    void rollsBackProjectWhenIndexInsertFails() {
        // This constraint exists only inside the test's disposable PostgreSQL container.
        jdbc.execute(
                "ALTER TABLE contextflow.index_generations ADD CONSTRAINT fail_bootstrap CHECK (status <> 'ACTIVE') NOT VALID");
        try {
            ServletException error =
                    assertThrows(
                            ServletException.class,
                            () ->
                                    mvc.perform(
                                            post(PROJECTS)
                                                    .contentType(MediaType.APPLICATION_JSON)
                                                    .content("{\"name\":\"Rollback probe\"}")));
            assertInstanceOf(DataIntegrityViolationException.class, error.getCause());
            assertEquals(
                    0,
                    jdbc.queryForObject(
                            "SELECT count(*) FROM contextflow.projects WHERE name = 'Rollback probe'",
                            Integer.class));
        } finally {
            jdbc.execute(
                    "ALTER TABLE contextflow.index_generations DROP CONSTRAINT fail_bootstrap");
        }
    }

    @Test
    void createBootstrapsExactlyOnceAndPatchDistinguishesMissingFromNull() throws Exception {
        String body =
                mvc.perform(
                                post(PROJECTS)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {"name":"Demo","description":"Keep me","ruleTemplateIds":[],"skillTemplateIds":[]}
                                                """))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.status").value("ACTIVE"))
                        .andExpect(jsonPath("$.projectIntelligenceEnabled").value(true))
                        .andExpect(jsonPath("$.ownerUserId").doesNotExist())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        var response = json.readTree(body);
        assertEquals(response.get("createdAt"), response.get("updatedAt"));
        UUID id = UUID.fromString(response.get("id").asText());
        assertEquals(
                List.of("ACTIVE"),
                jdbc.queryForList(
                        "SELECT status FROM contextflow.index_generations WHERE project_id = ?",
                        String.class,
                        id));
        String url = PROJECTS + "/" + id;
        mvc.perform(
                        patch(url)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"Renamed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Keep me"));
        mvc.perform(
                        patch(url)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"description\":null}"))
                .andExpect(status().isOk());
        mvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renamed"))
                .andExpect(jsonPath("$.description").value(org.hamcrest.Matchers.nullValue()));
        for (String invalid :
                List.of(
                        "{\"name\":null}",
                        "{\"name\":\" \"}",
                        "{\"status\":\"ACTIVE\"}",
                        "{\"description\":\"x\",\"ruleTemplateIds\":[\"" + id + "\"]}")) {
            mvc.perform(patch(url).contentType(MediaType.APPLICATION_JSON).content(invalid))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }
        // Keep the owner list independent of test order.
        jdbc.update("UPDATE contextflow.projects SET status = 'DELETED' WHERE id = ?", id);
    }

    @Test
    void listAndDetailEnforceOwnershipVisibilityAndPagination() throws Exception {
        UUID owner = LocalDemoIdentity.USER_ID;
        UUID other = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.users (id, email, display_name) VALUES (?, ?, 'Other')",
                other,
                other + "@example.test");
        UUID active = seedProject(owner, "ACTIVE");
        UUID archived = seedProject(owner, "ARCHIVED");
        UUID deleting = seedProject(owner, "DELETING");
        UUID deleted = seedProject(owner, "DELETED");
        UUID foreign = seedProject(other, "ACTIVE");
        UUID foreignDeleting = seedProject(other, "DELETING");
        // Equal timestamps exercise the id tie-breaker, independent of insertion order.
        jdbc.update(
                "UPDATE contextflow.projects SET updated_at = '2026-01-01T00:00:00Z' WHERE id IN (?, ?)",
                active,
                archived);
        String first =
                active.toString().compareTo(archived.toString()) < 0
                        ? active.toString()
                        : archived.toString();
        mvc.perform(get(PROJECTS).param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.items[0].id").value(first));
        mvc.perform(get(PROJECTS).param("status", "ARCHIVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(archived.toString()));
        for (String hidden : List.of("DELETING", "DELETED")) {
            mvc.perform(get(PROJECTS).param("status", hidden))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(0))
                    .andExpect(jsonPath("$.items").isEmpty());
        }
        for (UUID missing : List.of(deleted, foreign, foreignDeleting, UUID.randomUUID())) {
            mvc.perform(get(PROJECTS + "/" + missing))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
            mvc.perform(
                            patch(PROJECTS + "/" + missing)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"name\":\"X\"}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
        }
        mvc.perform(get(PROJECTS + "/" + deleting))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("PROJECT_DELETING"));
        mvc.perform(
                        patch(PROJECTS + "/" + archived)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"X\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        for (String invalidUrl :
                List.of("?size=101", "?size=0", "?page=-1", "/bad-uuid", "/1-1-1-1-1")) {
            mvc.perform(get(PROJECTS + invalidUrl))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }
        mvc.perform(
                        post(PROJECTS)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void copyOnCreateAndPatchFromTemplatesPreserveIndependence() throws Exception {
        UUID personaId = UUID.randomUUID();
        UUID ruleId = UUID.randomUUID();
        UUID skillId = UUID.randomUUID();
        insertTemplate(
                personaId, "PERSONA", "Architect", "Design persona", "Think in tradeoffs.", null);
        insertTemplate(
                ruleId,
                "PROJECT_RULE",
                "Mask Secrets",
                null,
                "Never emit raw secrets.",
                "MANDATORY");
        insertTemplate(
                skillId,
                "PROJECT_SKILL",
                "SQL Audit",
                "Checks parameterization",
                "Verify every SQL query uses bind params.",
                null);
        UUID createdProjectId = null;
        try {
            // Catalog endpoint visible to regular user and filterable by templateType
            mvc.perform(get("/api/v1/templates"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(3));
            mvc.perform(get("/api/v1/templates").param("templateType", "PROJECT_RULE"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].id").value(ruleId.toString()));

            // Create project with deduplicated ruleTemplateIds and skillTemplateIds
            String createBody =
                    mvc.perform(
                                    post(PROJECTS)
                                            .contentType(MediaType.APPLICATION_JSON)
                                            .content(
                                                    """
                                                    {
                                                      "name": "Template Copy Project",
                                                      "description": "Initial copy",
                                                      "ruleTemplateIds": ["%s", "%s"],
                                                      "skillTemplateIds": ["%s"]
                                                    }
                                                    """
                                                            .formatted(ruleId, ruleId, skillId)))
                            .andExpect(status().isCreated())
                            .andReturn()
                            .getResponse()
                            .getContentAsString();
            createdProjectId = UUID.fromString(json.readTree(createBody).get("id").asText());

            mvc.perform(get(PROJECTS + "/" + createdProjectId + "/intelligence"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.rules.length()").value(1))
                    .andExpect(jsonPath("$.rules[0].name").value("Mask Secrets"))
                    .andExpect(jsonPath("$.rules[0].content").value("Never emit raw secrets."))
                    .andExpect(jsonPath("$.rules[0].enforcementLevel").value("MANDATORY"))
                    .andExpect(jsonPath("$.skills.length()").value(1))
                    .andExpect(jsonPath("$.skills[0].name").value("SQL Audit"))
                    .andExpect(
                            jsonPath("$.skills[0].description").value("Checks parameterization"));

            // Edit and delete source templates: existing copied project rule/skill stay unchanged
            jdbc.update(
                    """
                    UPDATE contextflow.intelligence_templates
                    SET name = 'Mutated Rule', content = 'Mutated content'
                    WHERE id = ?
                    """,
                    ruleId);
            jdbc.update(
                    "DELETE FROM contextflow.intelligence_templates WHERE id IN (?, ?)",
                    ruleId,
                    skillId);

            mvc.perform(get(PROJECTS + "/" + createdProjectId + "/intelligence"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.rules.length()").value(1))
                    .andExpect(jsonPath("$.rules[0].name").value("Mask Secrets"))
                    .andExpect(jsonPath("$.rules[0].content").value("Never emit raw secrets."))
                    .andExpect(jsonPath("$.skills.length()").value(1))
                    .andExpect(jsonPath("$.skills[0].name").value("SQL Audit"));

            // Re-seed another skill template and apply via PATCH
            UUID extraSkillId = UUID.randomUUID();
            insertTemplate(
                    extraSkillId, "PROJECT_SKILL", "Extra Skill", null, "Appended on patch.", null);
            mvc.perform(
                            patch(PROJECTS + "/" + createdProjectId)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(
                                            """
                                            {"skillTemplateIds": ["%s"]}
                                            """
                                                    .formatted(extraSkillId)))
                    .andExpect(status().isOk());

            mvc.perform(get(PROJECTS + "/" + createdProjectId + "/intelligence"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.skills.length()").value(2));

            // Rejects unknown IDs and mismatched template types, rolling back POST cleanly
            UUID unknownId = UUID.randomUUID();
            for (String invalidPayload :
                    List.of(
                            "{\"name\":\"Fail Unknown\",\"ruleTemplateIds\":[\""
                                    + unknownId
                                    + "\"]}",
                            "{\"name\":\"Fail Persona As Rule\",\"ruleTemplateIds\":[\""
                                    + personaId
                                    + "\"]}",
                            "{\"name\":\"Fail Rule As Skill\",\"skillTemplateIds\":[\""
                                    + ruleId
                                    + "\"]}")) {
                mvc.perform(
                                post(PROJECTS)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(invalidPayload))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
            }
            assertEquals(
                    0,
                    jdbc.queryForObject(
                            "SELECT count(*) FROM contextflow.projects WHERE name LIKE 'Fail %'",
                            Integer.class));
        } finally {
            if (createdProjectId != null) {
                jdbc.update(
                        "UPDATE contextflow.projects SET status = 'DELETED' WHERE id = ?",
                        createdProjectId);
            }
            jdbc.update("DELETE FROM contextflow.intelligence_templates");
        }
    }

    private void insertTemplate(
            UUID id,
            String templateType,
            String name,
            String description,
            String content,
            String defaultEnforcementLevel) {
        jdbc.update(
                """
                INSERT INTO contextflow.intelligence_templates (
                    id, template_type, name, description, content, default_enforcement_level
                )
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                id,
                templateType,
                name,
                description,
                content,
                defaultEnforcementLevel);
    }

    private UUID seedProject(UUID owner, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.projects (id, owner_user_id, name, status) VALUES (?, ?, 'Seed', ?)",
                id,
                owner,
                status);
        return id;
    }
}
