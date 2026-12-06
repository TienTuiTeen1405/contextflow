package com.contextflow.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.export.service.ExportDocumentAssembler;
import com.contextflow.export.storage.ExportFileStorage;
import com.contextflow.export.worker.ExportCleanupWorker;
import com.contextflow.support.Pg16TestFixtures;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/** Failures while generating, expiry, and removal of files from the server. */
class ExportLifecycleIntegrationTest extends ExportIntegrationTestSupport {
    private final ExportCleanupWorker cleanup;

    @MockitoSpyBean private ExportFileStorage storage;
    @MockitoSpyBean private ExportDocumentAssembler assembler;

    ExportLifecycleIntegrationTest(
            MockMvc mvc, JdbcTemplate jdbc, ObjectMapper json, ExportCleanupWorker cleanup) {
        super(mvc, jdbc, json);
        this.cleanup = cleanup;
    }

    @Test
    void storageFailureIsReportedAsFailedJobWithoutFile() throws Exception {
        doThrow(new UncheckedIOException(new IOException("disk full")))
                .when(storage)
                .write(any(), any());

        String response =
                mvc.perform(createRequest("PROJECT_ARCHIVE", "JSON", projectId, null))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.status").value("FAILED"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        String exportId = json.readTree(response).get("id").asText();
        expectError(get("/api/v1/exports/{id}/download", exportId), 409, "CONFLICT_STALE_REVISION");
    }

    @Test
    void fileIsNotPublishedWhenProjectStartsDeletingMeanwhile() throws Exception {
        doAnswer(
                        invocation -> {
                            invocation.callRealMethod();
                            setProjectStatus("DELETING");
                            return null;
                        })
                .when(storage)
                .write(any(), any());

        expectError(
                createRequest("PROJECT_ARCHIVE", "JSON", projectId, null), 409, "PROJECT_DELETING");

        assertEquals(List.of("FAILED"), statuses());
        assertEquals(
                0,
                jdbc.queryForObject(
                        "SELECT count(storage_object_key) FROM contextflow.export_jobs",
                        Integer.class));
    }

    @Test
    void expiredFileCannotBeDownloadedAndIsPurged() throws Exception {
        JsonNode job = createExport("PERSONAL_INTELLIGENCE", "MARKDOWN", null, null);
        String exportId = job.get("id").asText();
        jdbc.update("UPDATE contextflow.export_jobs SET expires_at = now()");

        expectStatus(exportId, "EXPIRED");
        expectError(get("/api/v1/exports/{id}/download", exportId), 404, "RESOURCE_NOT_FOUND");
        assertTrue(Files.exists(file(exportId, "md")));

        cleanup.purge();

        expectStatus(exportId, "PURGED");
        expectError(get("/api/v1/exports/{id}/download", exportId), 404, "RESOURCE_NOT_FOUND");
        assertFalse(Files.exists(file(exportId, "md")));
    }

    @Test
    void cleanupRemovesFilesOfDeletingProjectsAndAbandonedJobsOnly() throws Exception {
        String deleting =
                createExport("PROJECT_ARCHIVE", "JSON", projectId, null).get("id").asText();
        String kept = createExport("PERSONAL_INTELLIGENCE", "JSON", null, null).get("id").asText();
        String abandoned =
                createExport("PERSONAL_INTELLIGENCE", "JSON", null, null).get("id").asText();
        jdbc.update(
                """
                UPDATE contextflow.export_jobs
                SET status = 'PROCESSING', completed_at = NULL, expires_at = NULL,
                    created_at = now() - interval '2 hours'
                WHERE id = ?::uuid
                """,
                abandoned);
        setProjectStatus("DELETING");

        cleanup.purge();

        assertFalse(Files.exists(file(deleting, "json")));
        assertFalse(Files.exists(file(abandoned, "json")));
        assertTrue(Files.exists(file(kept, "json")));
        expectStatus(abandoned, "FAILED");
        expectStatus(kept, "COMPLETED");
        assertTrue(statuses().contains("PURGED"));
    }

    @Test
    void exportOfDeletedConversationIsWithheld() throws Exception {
        UUID conversation = Pg16TestFixtures.insertConversation(jdbc, projectId, "Sắp xóa");
        String exportId =
                createExport("CONVERSATION", "JSON", projectId, conversation).get("id").asText();
        jdbc.update("UPDATE contextflow.conversations SET status = 'DELETING'");

        expectError(get("/api/v1/exports/{id}/download", exportId), 410, "SOURCE_DELETED");
        expectError(
                createRequest("CONVERSATION", "JSON", projectId, conversation),
                404,
                "RESOURCE_NOT_FOUND");
    }

    @Test
    void replayingKeyAfterConversationDeletedMidFlightStillReturnsNotFound() throws Exception {
        UUID conversation = Pg16TestFixtures.insertConversation(jdbc, projectId, "Xóa giữa chừng");
        doAnswer(
                        invocation -> {
                            CompletableFuture.runAsync(() ->
                                            jdbc.update(
                                                    "UPDATE contextflow.conversations SET status = 'DELETING' WHERE id = ?",
                                                    conversation))
                                    .join();
                            return invocation.callRealMethod();
                        })
                .when(assembler)
                .assemble(any(), any(), any());

        String key = UUID.randomUUID().toString();
        expectError(
                createRequest(key, "CONVERSATION", "JSON", projectId, conversation),
                404,
                "RESOURCE_NOT_FOUND");
        assertEquals(List.of("FAILED"), statuses());
        assertEquals(
                0,
                jdbc.queryForObject(
                        "SELECT count(storage_object_key) FROM contextflow.export_jobs",
                        Integer.class));

        expectError(
                createRequest(key, "CONVERSATION", "JSON", projectId, conversation),
                404,
                "RESOURCE_NOT_FOUND");
        assertEquals(1, countJobs());
    }

    @Test
    void orphanFileIsDeletedWhenJobWasClosedBeforePublish() throws Exception {
        doAnswer(
                        invocation -> {
                            invocation.callRealMethod();
                            jdbc.update(
                                    "UPDATE contextflow.export_jobs SET status = 'FAILED', storage_object_key = NULL");
                            return null;
                        })
                .when(storage)
                .write(any(), any());

        String response =
                mvc.perform(createRequest("PERSONAL_INTELLIGENCE", "JSON", null, null))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.status").value("FAILED"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        String exportId = json.readTree(response).get("id").asText();
        assertFalse(Files.exists(file(exportId, "json")));
    }

    private void expectStatus(String exportId, String expected) throws Exception {
        mvc.perform(get("/api/v1/exports/{id}", exportId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(expected));
    }

    private void setProjectStatus(String projectStatus) {
        jdbc.update(
                "UPDATE contextflow.projects SET status = ? WHERE id = ?",
                projectStatus,
                projectId);
    }

    private List<String> statuses() {
        return jdbc.queryForList("SELECT status FROM contextflow.export_jobs", String.class);
    }

    private static Path file(String exportId, String extension) {
        return STORAGE.resolve(exportId + "." + extension);
    }
}
