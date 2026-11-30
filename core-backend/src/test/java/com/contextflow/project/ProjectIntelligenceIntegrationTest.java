package com.contextflow.project;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.contextflow.identity.demo.LocalDemoIdentity;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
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

@SpringBootTest(properties = "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties")
@AutoConfigureMockMvc
@ActiveProfiles("local-demo")
@Testcontainers
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class ProjectIntelligenceIntegrationTest {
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
    void aggregateIncludesOrderedDisabledEntriesAndKeepsSwitchesIndependent() throws Exception {
        String project = project();
        JsonNode rule =
                create(
                        project + "/rules",
                        """
                        {"name":"Default rule","content":"R"}
                        """);
        assertEquals("OVERRIDABLE", rule.get("enforcementLevel").asText());
        assertEquals(100, rule.get("priority").intValue());
        assertTrue(rule.get("isEnabled").booleanValue());
        JsonNode mandatory =
                create(
                        project + "/rules",
                        """
                        {"name":"Mandatory rule","content":"M","enforcementLevel":"MANDATORY","priority":200,"isEnabled":false}
                        """);
        JsonNode skill =
                create(
                        project + "/skills",
                        """
                        {"name":"Default skill","content":"S","description":"original"}
                        """);
        assertTrue(skill.get("isEnabled").booleanValue());
        assertEquals(100, skill.get("priority").intValue());
        JsonNode firstSkill =
                create(
                        project + "/skills",
                        """
                        {"name":"Disabled skill","content":"S","priority":0,"isEnabled":false}
                        """);

        String settings = project + "/intelligence";
        request(put(settings), "{\"projectInformation\":\"Context\"}", 200);
        JsonNode off = request(put(settings), "{\"projectIntelligenceEnabled\":false}", 200);
        assertEquals("Context", off.get("projectInformation").asText());
        assertFalse(off.get("projectIntelligenceEnabled").booleanValue());
        assertEquals(2, off.get("rules").size());
        assertEquals(mandatory, off.at("/rules/0"));
        assertEquals(rule, off.at("/rules/1"));
        assertEquals(firstSkill, off.at("/skills/0"));
        assertEquals(skill, off.at("/skills/1"));
        JsonNode on =
                request(
                        put(settings),
                        "{\"projectIntelligenceEnabled\":true,\"projectInformation\":null}",
                        200);
        assertTrue(on.get("projectInformation").isNull());
        assertEquals(off.get("rules"), on.get("rules"));
        assertEquals(off.get("skills"), on.get("skills"));
        assertEquals(on, request(get(settings), null, 200));

        String skillUrl = project + "/skills/" + skill.get("id").asText();
        JsonNode patched = request(patch(skillUrl), "{\"priority\":1,\"isEnabled\":false}", 200);
        assertEquals("original", patched.get("description").asText());
        assertFalse(patched.get("isEnabled").booleanValue());
        assertTrue(
                request(patch(skillUrl), "{\"description\":null}", 200)
                        .get("description")
                        .isNull());
        String ruleUrl = project + "/rules/" + rule.get("id").asText();
        JsonNode patchedRule =
                request(
                        patch(ruleUrl),
                        """
                        {"name":"Renamed","content":"New","enforcementLevel":"MANDATORY","priority":0,"isEnabled":false}
                        """,
                        200);
        assertEquals("Renamed", patchedRule.get("name").asText());
        assertEquals("MANDATORY", patchedRule.get("enforcementLevel").asText());
        assertEquals(patchedRule, request(get(settings), null, 200).at("/rules/0"));
        mvc.perform(delete(ruleUrl))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        mvc.perform(delete(skillUrl))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        assertEquals(1, request(get(settings), null, 200).get("rules").size());
        assertEquals(1, request(get(settings), null, 200).get("skills").size());
    }

    @Test
    void childIdsAreScopedToTheirParentAndOwnerBeforeEveryOperation() throws Exception {
        String a = project(), b = project();
        for (String kind : List.of("/rules", "/skills")) {
            JsonNode created = create(a + kind, "{\"name\":\"Private\",\"content\":\"Original\"}");
            String wrong = b + kind + "/" + created.get("id").asText();
            error(patch(wrong), "{\"name\":\"Changed\"}", 404, "RESOURCE_NOT_FOUND");
            error(delete(wrong), null, 404, "RESOURCE_NOT_FOUND");
            assertEquals(
                    0, request(get(b + "/intelligence"), null, 200).get(kind.substring(1)).size());
            assertEquals(
                    created,
                    request(get(a + "/intelligence"), null, 200).get(kind.substring(1)).get(0));
        }

        UUID id = UUID.fromString(a.substring(a.lastIndexOf('/') + 1));
        jdbc.update("UPDATE contextflow.projects SET status = 'DELETING' WHERE id = ?", id);
        assertProjectError(a, 409, "PROJECT_DELETING");
        UUID other = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.users (id, email, display_name) VALUES (?, ?, 'Other')",
                other,
                other + "@example.test");
        jdbc.update("UPDATE contextflow.projects SET owner_user_id = ? WHERE id = ?", other, id);
        assertProjectError(a, 404, "RESOURCE_NOT_FOUND");
        jdbc.update(
                "UPDATE contextflow.projects SET status = 'DELETED', owner_user_id = ? WHERE id = ?",
                LocalDemoIdentity.USER_ID,
                id);
        assertProjectError(a, 404, "RESOURCE_NOT_FOUND");
        assertProjectError(PROJECTS + "/" + UUID.randomUUID(), 404, "RESOURCE_NOT_FOUND");
    }

    @Test
    void rejectsInvalidBodiesAndMalformedIdentifiers() throws Exception {
        String project = project();
        for (String kind : List.of("/rules", "/skills")) {
            String collection = project + kind;
            for (String input :
                    List.of(
                            "{\"name\":\"  \",\"content\":\"x\"}",
                            "{\"name\":\"x\"}",
                            "{\"name\":\"x\",\"content\":\"x\",\"priority\":-1}")) {
                error(post(collection), input, 400, "VALIDATION_ERROR");
            }
            String item =
                    collection
                            + "/"
                            + create(collection, "{\"name\":\"x\",\"content\":\"x\"}")
                                    .get("id")
                                    .asText();
            for (String input :
                    List.of(
                            "{}",
                            "{\"name\":\" \"}",
                            "{\"name\":null}",
                            "{\"isEnabled\":null}",
                            "{\"priority\":-0.5}",
                            "{\"priority\":2147483648}",
                            "{\"priority\":-1}")) {
                error(patch(item), input, 400, "VALIDATION_ERROR");
            }
            error(delete(collection + "/1-1-1-1-1"), null, 400, "VALIDATION_ERROR");
        }
        for (String level : List.of("\"INVALID\"", "1")) {
            error(
                    post(project + "/rules"),
                    "{\"name\":\"x\",\"content\":\"x\",\"enforcementLevel\":" + level + "}",
                    400,
                    "VALIDATION_ERROR");
        }
        error(get(PROJECTS + "/bad-id/intelligence"), null, 400, "VALIDATION_ERROR");
    }

    private void assertProjectError(String project, int status, String code) throws Exception {
        error(get(project + "/intelligence"), null, status, code);
        error(
                put(project + "/intelligence"),
                "{\"projectIntelligenceEnabled\":false}",
                status,
                code);
        for (String kind : List.of("/rules", "/skills")) {
            String collection = project + kind;
            String child = collection + "/" + UUID.randomUUID();
            error(post(collection), "{\"name\":\"New\",\"content\":\"x\"}", status, code);
            error(patch(child), "{\"name\":\"New\"}", status, code);
            error(delete(child), null, status, code);
        }
    }

    private String project() throws Exception {
        return PROJECTS + "/" + create(PROJECTS, "{\"name\":\"Test project\"}").get("id").asText();
    }

    private JsonNode create(String url, String body) throws Exception {
        return request(post(url), body, 201);
    }

    private void error(MockHttpServletRequestBuilder builder, String body, int status, String code)
            throws Exception {
        assertEquals(code, request(builder, body, status).at("/error/code").asText());
    }

    private JsonNode request(MockHttpServletRequestBuilder builder, String body, int expected)
            throws Exception {
        if (body != null) builder.contentType(MediaType.APPLICATION_JSON).content(body);
        return json.readTree(
                mvc.perform(builder)
                        .andExpect(status().is(expected))
                        .andReturn()
                        .getResponse()
                        .getContentAsByteArray());
    }
}
