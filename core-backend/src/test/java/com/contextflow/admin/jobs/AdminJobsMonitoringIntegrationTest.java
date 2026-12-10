package com.contextflow.admin.jobs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.identity.UserIdentity;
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
            "contextflow.admin.kek-rotation.scheduling-enabled=false",
            "contextflow.knowledge.outbox.scheduling-enabled=false"
        })
@AutoConfigureMockMvc
@Testcontainers
class AdminJobsMonitoringIntegrationTest {

    private static final String JOBS_ENDPOINT = "/api/v1/admin/jobs";
    private static final String OUTBOX_ENDPOINT = "/api/v1/admin/embedding-outbox";
    private static final String RESUME_ENDPOINT = "/api/v1/admin/embedding-outbox/resume";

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

    private UUID userId;
    private UUID adminId;
    private UUID projectOneId;
    private UUID projectTwoId;

    @BeforeEach
    void prepareDatabase() {
        userId = UUID.randomUUID();
        adminId = UUID.randomUUID();
        projectOneId = UUID.randomUUID();
        projectTwoId = UUID.randomUUID();

        insertUser(userId, "jobs-user@example.com", "USER");
        insertUser(adminId, "jobs-admin@example.com", "ADMIN");
        insertProject(projectOneId, userId, "Jobs Project One");
        insertProject(projectTwoId, userId, "Jobs Project Two");
    }

    @AfterEach
    void cleanDatabase() {
        jdbc.update("DELETE FROM contextflow.embedding_outbox");
        jdbc.update("DELETE FROM contextflow.knowledge_chunks");
        jdbc.update("DELETE FROM contextflow.knowledge_items");
        jdbc.update("DELETE FROM contextflow.index_generations");
        jdbc.update("DELETE FROM contextflow.ai_jobs");
        jdbc.update(
                "DELETE FROM contextflow.projects WHERE id IN (?, ?)", projectOneId, projectTwoId);
        jdbc.update("DELETE FROM contextflow.users WHERE id IN (?, ?)", userId, adminId);
    }

    @Test
    void unauthenticatedAndNonAdminUsersCannotAccessMonitoringEndpoints() throws Exception {
        mvc.perform(get(JOBS_ENDPOINT))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        performAs(userId, "ROLE_USER", get(JOBS_ENDPOINT))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        performAs(userId, "ROLE_ADMIN", get(OUTBOX_ENDPOINT))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        performAs(userId, "ROLE_USER", post(RESUME_ENDPOINT))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void listsFiltersAndPaginatesAiJobs() throws Exception {
        UUID job1 = UUID.randomUUID();
        UUID job2 = UUID.randomUUID();
        UUID job3 = UUID.randomUUID();

        insertAiJob(job1, projectOneId, "CHAPTER_TOPIC_DETECTION", "COMPLETED", null);
        insertAiJob(
                job2, projectOneId, "CHAPTER_SUMMARY_GENERATION", "FAILED", "PROVIDER_UNAVAILABLE");
        insertAiJob(job3, null, "CREDENTIAL_KEK_ROTATION", "COMPLETED", null);

        performAs(adminId, "ROLE_ADMIN", get(JOBS_ENDPOINT + "?page=0&size=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.hasNext").value(true));

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        get(JOBS_ENDPOINT + "?status=FAILED&projectId=" + projectOneId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(job2.toString()))
                .andExpect(jsonPath("$.items[0].errorCode").value("PROVIDER_UNAVAILABLE"));

        performAs(adminId, "ROLE_ADMIN", get(JOBS_ENDPOINT + "?jobType=CREDENTIAL_KEK_ROTATION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(job3.toString()));

        performAs(adminId, "ROLE_ADMIN", get(JOBS_ENDPOINT + "?status=BOGUS"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void listsFiltersAndResumesBlockedEmbeddingOutboxRows() throws Exception {
        UUID outboxConfigP1 =
                insertOutboxRow(
                        projectOneId,
                        "CONFIGURATION_BLOCKED",
                        "CONFIGURATION_BLOCKED",
                        "PLATFORM_CREDENTIAL_UNAVAILABLE",
                        0);
        UUID outboxQuotaP1 =
                insertOutboxRow(
                        projectOneId,
                        "HARD_QUOTA_BLOCKED",
                        "HARD_QUOTA_BLOCKED",
                        "PROVIDER_QUOTA_EXHAUSTED",
                        1);
        UUID outboxCompletedP1 = insertOutboxRow(projectOneId, "COMPLETED", null, null, 2);
        UUID outboxFailedP1 =
                insertOutboxRow(
                        projectOneId, "FAILED", "PERMANENT_INPUT_ERROR", "VALIDATION_ERROR", 3);
        UUID outboxConfigP2 =
                insertOutboxRow(
                        projectTwoId,
                        "CONFIGURATION_BLOCKED",
                        "CONFIGURATION_BLOCKED",
                        "PLATFORM_CREDENTIAL_UNAVAILABLE",
                        0);

        performAs(adminId, "ROLE_ADMIN", get(OUTBOX_ENDPOINT + "?projectId=" + projectOneId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4));

        // Reject non-blocked status in resume request
        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        post(RESUME_ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"statuses\":[\"FAILED\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        // Resume only projectOneId blocked rows
        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        post(RESUME_ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"projectId\":\"" + projectOneId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumedCount").value(2))
                .andExpect(jsonPath("$.projectId").value(projectOneId.toString()));

        assertThat(fetchOutboxStatus(outboxConfigP1)).isEqualTo("PENDING");
        assertThat(fetchOutboxStatus(outboxQuotaP1)).isEqualTo("PENDING");
        assertThat(fetchOutboxStatus(outboxCompletedP1)).isEqualTo("COMPLETED");
        assertThat(fetchOutboxStatus(outboxFailedP1)).isEqualTo("FAILED");
        assertThat(fetchOutboxStatus(outboxConfigP2)).isEqualTo("CONFIGURATION_BLOCKED");

        // Resume remaining global blocked rows with empty body
        performAs(adminId, "ROLE_ADMIN", post(RESUME_ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumedCount").value(1));

        assertThat(fetchOutboxStatus(outboxConfigP2)).isEqualTo("PENDING");
    }

    private void insertUser(UUID id, String email, String role) {
        jdbc.update(
                """
                INSERT INTO contextflow.users (id, email, display_name, role, status)
                VALUES (?, ?, ?, ?, 'ACTIVE')
                """,
                id,
                email,
                "Jobs Test",
                role);
    }

    private void insertProject(UUID projectId, UUID ownerUserId, String name) {
        jdbc.update(
                """
                INSERT INTO contextflow.projects (id, owner_user_id, name, status)
                VALUES (?, ?, ?, 'ACTIVE')
                """,
                projectId,
                ownerUserId,
                name);
    }

    private void insertAiJob(
            UUID jobId, UUID projectId, String jobType, String status, String errorCode) {
        jdbc.update(
                """
                INSERT INTO contextflow.ai_jobs (
                    id, project_id, initiated_by_user_id, correlation_id,
                    job_type, target_scope_type, status, error_code
                )
                VALUES (?, ?, ?, ?, ?, 'PROJECT', ?, ?)
                """,
                jobId,
                projectId,
                adminId,
                UUID.randomUUID(),
                jobType,
                status,
                errorCode);
    }

    private UUID insertOutboxRow(
            UUID projectId,
            String status,
            String errorCategory,
            String lastErrorCode,
            int chunkIndex) {
        UUID generationId = ensureIndexGeneration(projectId);
        UUID itemId = ensureKnowledgeItem(projectId);
        UUID chunkId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.knowledge_chunks (
                    id, project_id, knowledge_item_id, index_generation_id,
                    source_type, source_revision, chunk_index, content, search_text
                )
                VALUES (?, ?, ?, ?, 'PROMOTED_QUOTE', 1, ?, 'content', 'content')
                """,
                chunkId,
                projectId,
                itemId,
                generationId,
                chunkIndex);

        UUID outboxId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.embedding_outbox (
                    id, project_id, knowledge_item_id, chunk_id, index_generation_id,
                    source_revision, idempotency_key, status, error_category,
                    estimated_tokens, attempt_count, last_error_code
                )
                VALUES (?, ?, ?, ?, ?, 1, ?, ?, ?, 42, 1, ?)
                """,
                outboxId,
                projectId,
                itemId,
                chunkId,
                generationId,
                "idem-" + outboxId,
                status,
                errorCategory,
                lastErrorCode);
        return outboxId;
    }

    private UUID ensureIndexGeneration(UUID projectId) {
        List<UUID> existing =
                jdbc.query(
                        "SELECT id FROM contextflow.index_generations WHERE project_id = ? LIMIT 1",
                        (rs, idx) -> rs.getObject("id", UUID.class),
                        projectId);
        if (!existing.isEmpty()) {
            return existing.getFirst();
        }
        UUID id = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.index_generations (
                    id, project_id, embedding_model, output_dimensionality, status
                )
                VALUES (?, ?, 'gemini-embedding-2', 1536, 'ACTIVE')
                """,
                id,
                projectId);
        return id;
    }

    private UUID ensureKnowledgeItem(UUID projectId) {
        List<UUID> existing =
                jdbc.query(
                        "SELECT id FROM contextflow.knowledge_items WHERE project_id = ? LIMIT 1",
                        (rs, idx) -> rs.getObject("id", UUID.class),
                        projectId);
        if (!existing.isEmpty()) {
            return existing.getFirst();
        }
        UUID id = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.knowledge_items (
                    id, project_id, item_type, content
                )
                VALUES (?, ?, 'PROMOTED_QUOTE', 'sample content')
                """,
                id,
                projectId);
        return id;
    }

    private String fetchOutboxStatus(UUID outboxId) {
        return jdbc.queryForObject(
                "SELECT status FROM contextflow.embedding_outbox WHERE id = ?",
                String.class,
                outboxId);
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
