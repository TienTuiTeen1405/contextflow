package com.contextflow.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.support.Pg16TestFixtures;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Create, status and download endpoints: metadata, headers, idempotency and access rules. */
class ExportApiIntegrationTest extends ExportIntegrationTestSupport {
    ExportApiIntegrationTest(MockMvc mvc, JdbcTemplate jdbc, ObjectMapper json) {
        super(mvc, jdbc, json);
    }

    @Test
    void createsJobThenReportsStatusAndDownloadsBothFormats() throws Exception {
        for (List<String> format :
                List.of(
                        List.of("MARKDOWN", "md", "text/markdown;charset=UTF-8"),
                        List.of("JSON", "json", "application/json"))) {
            JsonNode job = createExport("PROJECT_ARCHIVE", format.get(0), projectId, null);
            String exportId = job.get("id").asText();
            String fileName =
                    "contextflow-project-archive-%s.%s".formatted(exportId, format.get(1));

            mvc.perform(get("/api/v1/exports/{exportId}", exportId))
                    .andExpect(status().isOk())
                    .andExpect(content().json(job.toString(), true))
                    .andExpect(jsonPath("$.projectId").value(projectId.toString()))
                    .andExpect(jsonPath("$.fileName").value(fileName))
                    .andExpect(jsonPath("$.expiresAt").isNotEmpty())
                    .andExpect(jsonPath("$.storageObjectKey").doesNotExist());

            mvc.perform(get("/api/v1/exports/{exportId}/download", exportId))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Type", format.get(2)))
                    .andExpect(
                            header().string(
                                            "Content-Disposition",
                                            "attachment; filename=\"" + fileName + "\""))
                    .andExpect(header().string("Cache-Control", "no-store"))
                    .andExpect(
                            header().longValue(
                                            "Content-Length", job.get("fileSizeBytes").asLong()));
        }
    }

    @Test
    void sameKeyReturnsSameJobAndRejectsAnotherPayload() throws Exception {
        String key = UUID.randomUUID().toString();
        String first = createdId(key, "MARKDOWN");
        assertEquals(first, createdId(key, "MARKDOWN"));
        expectError(
                createRequest(key, "PROJECT_ARCHIVE", "JSON", projectId, null),
                409,
                "IDEMPOTENCY_KEY_REUSED");
        assertEquals(1, countJobs());
    }

    @Test
    void concurrentRequestsWithOneKeyCreateOneJob() throws Exception {
        String key = UUID.randomUUID().toString();
        Callable<String> request =
                () ->
                        json.readTree(
                                        mvc.perform(
                                                        createRequest(
                                                                key,
                                                                "PERSONAL_INTELLIGENCE",
                                                                "JSON",
                                                                null,
                                                                null))
                                                .andExpect(status().isCreated())
                                                .andReturn()
                                                .getResponse()
                                                .getContentAsString())
                                .get("id")
                                .asText();
        try (ExecutorService executor = Executors.newFixedThreadPool(4)) {
            List<Future<String>> results =
                    executor.invokeAll(List.of(request, request, request, request));
            String id = results.getFirst().get();
            for (Future<String> result : results) {
                assertEquals(id, result.get());
            }
        }
        assertEquals(1, countJobs());
    }

    @Test
    void rejectsMissingKeyInvalidBodiesAndMismatchedTargets() throws Exception {
        UUID conversation = Pg16TestFixtures.insertConversation(jdbc, projectId, "Hội thoại");
        expectError(
                post("/api/v1/exports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"exportScope\":\"PROJECT_ARCHIVE\",\"exportFormat\":\"JSON\"}"),
                400,
                "VALIDATION_ERROR");
        for (var request :
                List.of(
                        createRequest(" ", "PROJECT_ARCHIVE", "JSON", projectId, null),
                        createRequest("k".repeat(256), "PROJECT_ARCHIVE", "JSON", projectId, null),
                        createRequest("EVERYTHING", "JSON", projectId, null),
                        createRequest("PROJECT_ARCHIVE", "PDF", projectId, null),
                        createRequest("PROJECT_ARCHIVE", null, projectId, null),
                        createRequest("PROJECT_ARCHIVE", "JSON", null, null),
                        createRequest("PROJECT_CONFIGURATION", "JSON", projectId, conversation),
                        createRequest("CONVERSATION", "JSON", projectId, null),
                        createRequest("CONVERSATION", "JSON", null, conversation),
                        createRequest("PERSONAL_INTELLIGENCE", "JSON", projectId, null))) {
            expectError(request, 400, "VALIDATION_ERROR");
        }
        expectError(get("/api/v1/exports/not-a-uuid"), 400, "VALIDATION_ERROR");
        assertEquals(0, countJobs());
    }

    @Test
    void hidesOtherUsersDataAndBlocksDeletingProjects() throws Exception {
        UUID otherUser = UUID.randomUUID();
        Pg16TestFixtures.ensureUser(jdbc, otherUser, otherUser + "@example.test", "Other");
        UUID foreignProject =
                Pg16TestFixtures.insertProject(jdbc, otherUser, "Của người khác", "ACTIVE");
        UUID foreignConversation =
                Pg16TestFixtures.insertConversation(jdbc, foreignProject, "Riêng tư");

        expectError(
                createRequest("PROJECT_ARCHIVE", "JSON", foreignProject, null),
                404,
                "RESOURCE_NOT_FOUND");
        expectError(
                createRequest("CONVERSATION", "JSON", projectId, foreignConversation),
                404,
                "RESOURCE_NOT_FOUND");

        String exportId =
                createExport("PROJECT_ARCHIVE", "JSON", projectId, null).get("id").asText();
        jdbc.update("UPDATE contextflow.export_jobs SET user_id = ?", otherUser);
        expectError(get("/api/v1/exports/{id}", exportId), 404, "RESOURCE_NOT_FOUND");
        expectError(get("/api/v1/exports/{id}/download", exportId), 404, "RESOURCE_NOT_FOUND");

        jdbc.update("UPDATE contextflow.export_jobs SET user_id = ?", DEMO_USER);
        jdbc.update("UPDATE contextflow.projects SET status = 'DELETING' WHERE id = ?", projectId);
        expectError(get("/api/v1/exports/{id}", exportId), 409, "PROJECT_DELETING");
        expectError(get("/api/v1/exports/{id}/download", exportId), 409, "PROJECT_DELETING");
        expectError(
                createRequest("PROJECT_ARCHIVE", "JSON", projectId, null), 409, "PROJECT_DELETING");
        assertEquals(1, countJobs());
    }

    private String createdId(String key, String format) throws Exception {
        String response =
                mvc.perform(createRequest(key, "PROJECT_ARCHIVE", format, projectId, null))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        return json.readTree(response).get("id").asText();
    }
}
