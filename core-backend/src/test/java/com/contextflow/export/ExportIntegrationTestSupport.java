package com.contextflow.export;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.support.Pg16TestFixtures;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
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
import org.testcontainers.utility.DockerImageName;

/** One PostgreSQL 16 container and a temporary export folder shared by the export tests. */
@SpringBootTest(
        properties = {
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties",
            "contextflow.knowledge.outbox.scheduling-enabled=false",
            "contextflow.ai.worker.scheduling-enabled=false"
        })
@AutoConfigureMockMvc
@ActiveProfiles("local-demo")
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
abstract class ExportIntegrationTestSupport {
    static final UUID DEMO_USER = LocalDemoIdentity.USER_ID;
    static final Path STORAGE = Path.of("target", "export-test-files").toAbsolutePath();

    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>(
                    DockerImageName.parse("pgvector/pgvector:0.8.1-pg16")
                            .asCompatibleSubstituteFor("postgres"));

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        properties.add("spring.datasource.username", POSTGRES::getUsername);
        properties.add("spring.datasource.password", POSTGRES::getPassword);
        properties.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        properties.add("spring.flyway.user", POSTGRES::getUsername);
        properties.add("spring.flyway.password", POSTGRES::getPassword);
        properties.add("contextflow.export.storage-directory", STORAGE::toString);
    }

    final MockMvc mvc;
    final JdbcTemplate jdbc;
    final ObjectMapper json;

    UUID projectId;

    @BeforeEach
    void resetData() {
        jdbc.update("DELETE FROM contextflow.operation_receipts");
        jdbc.update("DELETE FROM contextflow.export_jobs");
        jdbc.update("DELETE FROM contextflow.sot_decisions");
        jdbc.update("DELETE FROM contextflow.projects");
        projectId = Pg16TestFixtures.insertProject(jdbc, DEMO_USER, "Dự án demo", "ACTIVE");
    }

    MockHttpServletRequestBuilder createRequest(
            String key, String scope, String format, UUID project, UUID conversation) {
        ObjectNode body = json.createObjectNode();
        body.put("exportScope", scope).put("exportFormat", format);
        body.put("projectId", project == null ? null : project.toString());
        body.put("conversationId", conversation == null ? null : conversation.toString());
        return post("/api/v1/exports")
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body.toString());
    }

    MockHttpServletRequestBuilder createRequest(
            String scope, String format, UUID project, UUID conversation) {
        return createRequest(UUID.randomUUID().toString(), scope, format, project, conversation);
    }

    /** Creates an export that must complete and returns the job. */
    JsonNode createExport(String scope, String format, UUID project, UUID conversation)
            throws Exception {
        String response =
                mvc.perform(createRequest(scope, format, project, conversation))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.status").value("COMPLETED"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(response);
    }

    String exportContent(String scope, String format, UUID project, UUID conversation)
            throws Exception {
        String exportId = createExport(scope, format, project, conversation).get("id").asText();
        return mvc.perform(get("/api/v1/exports/{exportId}/download", exportId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }

    void expectError(MockHttpServletRequestBuilder request, int httpStatus, String code)
            throws Exception {
        mvc.perform(request)
                .andExpect(status().is(httpStatus))
                .andExpect(jsonPath("$.error.code").value(code));
    }

    int countJobs() {
        return jdbc.queryForObject("SELECT count(*) FROM contextflow.export_jobs", Integer.class);
    }
}
