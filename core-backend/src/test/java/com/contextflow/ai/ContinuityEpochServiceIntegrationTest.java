package com.contextflow.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.contextflow.ai.service.ContinuityEpochBootstrap;
import com.contextflow.ai.service.ContinuityEpochRecord;
import com.contextflow.ai.service.ContinuityEpochService;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.identity.demo.LocalDemoIdentity;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestConstructor;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(
        properties = {
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties",
            "contextflow.knowledge.outbox.scheduling-enabled=false"
        })
@ActiveProfiles("local-demo")
@Testcontainers
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class ContinuityEpochServiceIntegrationTest {
    private static final UUID DEMO_USER = LocalDemoIdentity.USER_ID;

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

    private final ContinuityEpochBootstrap bootstrap;
    private final ContinuityEpochService epochService;
    private final JdbcTemplate jdbc;

    @AfterEach
    void restoreDefaults() {
        jdbc.update("DELETE FROM contextflow.projects");
        jdbc.update(
                """
                UPDATE contextflow.task_model_registry
                SET primary_model = 'gemini-3.8-flash',
                    api_interface = 'INTERACTIONS',
                    is_enabled = true
                WHERE task_type IN ('CHAT_MAIN', 'CHAT_SUB_BRANCH')
                """);
    }

    @Test
    void bootstrapUsesRealTaskModelRegistryConfigInsteadOfMockModel() {
        ScopeIds scope = insertScope();
        UUID epochId =
                bootstrap.initializeForMainStage(scope.projectId, scope.convId, scope.stageId);

        var row =
                jdbc.queryForMap(
                        """
                        SELECT provider, api_interface, model, epoch_no, status,
                               octet_length(compatibility_key) AS key_len
                        FROM contextflow.continuity_epochs
                        WHERE id = ?
                        """,
                        epochId);
        assertEquals("MOCK", row.get("provider"));
        assertEquals("INTERACTIONS", row.get("api_interface"));
        assertEquals("gemini-3.8-flash", row.get("model"));
        assertEquals(1L, row.get("epoch_no"));
        assertEquals("ACTIVE", row.get("status"));
        assertEquals(32, ((Number) row.get("key_len")).intValue());
    }

    @Test
    void ensureActiveEpochReusesMatchingAndRotatesOnCompatibilityChangeOrInvalidation() {
        ScopeIds scope = insertScope();
        UUID initialId =
                bootstrap.initializeForMainStage(scope.projectId, scope.convId, scope.stageId);

        ContinuityEpochRecord reused =
                epochService.ensureActiveEpoch(scope.projectId, scope.convId, scope.stageId, null);
        assertEquals(initialId, reused.getId());
        assertEquals(1L, reused.getEpochNo());

        jdbc.update(
                "UPDATE contextflow.task_model_registry SET primary_model = 'gemini-3.5-flash-lite' WHERE task_type = 'CHAT_MAIN'");

        ContinuityEpochRecord rotated =
                epochService.ensureActiveEpoch(scope.projectId, scope.convId, scope.stageId, null);
        assertNotEquals(initialId, rotated.getId());
        assertEquals(2L, rotated.getEpochNo());
        assertEquals("gemini-3.5-flash-lite", rotated.getModel());

        var oldRow =
                jdbc.queryForMap(
                        "SELECT status, invalidation_reason FROM contextflow.continuity_epochs WHERE id = ?",
                        initialId);
        assertEquals("INVALIDATED", oldRow.get("status"));
        assertEquals("COMPATIBILITY_MISMATCH", oldRow.get("invalidation_reason"));

        jdbc.update(
                "UPDATE contextflow.continuity_epochs SET status = 'INVALIDATED', invalidation_reason = 'CREDENTIAL_REMOVED' WHERE id = ?",
                rotated.getId());

        ContinuityEpochRecord recovered =
                epochService.ensureActiveEpoch(scope.projectId, scope.convId, scope.stageId, null);
        assertEquals(3L, recovered.getEpochNo());
        assertEquals("ACTIVE", recovered.getStatus());
    }

    @Test
    void ensureActiveEpochSupportsSubBranchAndRejectsDisabledTaskModel() {
        ScopeIds scope = insertScope();
        UUID mainEpochId =
                bootstrap.initializeForMainStage(scope.projectId, scope.convId, scope.stageId);
        UUID anchorTurnId = UUID.randomUUID();
        UUID reqId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.ai_requests (
                    id, user_id, project_id, conversation_id, main_stage_id, epoch_id,
                    idempotency_key, payload_hash, correlation_id, status, finished_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, decode(repeat('ab', 32), 'hex'), ?, 'COMPLETED', now())
                """,
                reqId,
                DEMO_USER,
                scope.projectId,
                scope.convId,
                scope.stageId,
                mainEpochId,
                "req-" + reqId,
                UUID.randomUUID());
        jdbc.update(
                """
                INSERT INTO contextflow.turns (
                    id, project_id, conversation_id, main_stage_id, request_id,
                    sequence_no, user_content_blocks, assistant_text
                )
                VALUES (?, ?, ?, ?, ?, 1, '[{"type":"TEXT","text":"Anchor"}]'::jsonb, 'Ok')
                """,
                anchorTurnId,
                scope.projectId,
                scope.convId,
                scope.stageId,
                reqId);
        UUID subBranchId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.sub_branches (
                    id, project_id, conversation_id, main_stage_id, anchor_turn_id, title
                )
                VALUES (?, ?, ?, ?, ?, 'Branch 1')
                """,
                subBranchId,
                scope.projectId,
                scope.convId,
                scope.stageId,
                anchorTurnId);

        ContinuityEpochRecord branchEpoch =
                epochService.ensureActiveEpoch(
                        scope.projectId, scope.convId, scope.stageId, subBranchId);
        assertEquals("SUB_BRANCH", branchEpoch.getRouteKind());
        assertEquals(subBranchId, branchEpoch.getRouteId());
        assertEquals("gemini-3.8-flash", branchEpoch.getModel());

        jdbc.update(
                "UPDATE contextflow.task_model_registry SET is_enabled = false WHERE task_type = 'CHAT_MAIN'");
        ApiProblem ex =
                assertThrows(
                        ApiProblem.class,
                        () ->
                                epochService.ensureActiveEpoch(
                                        scope.projectId, scope.convId, scope.stageId, null));
        assertEquals(ErrorCode.PROVIDER_UNAVAILABLE, ex.code());
    }

    private ScopeIds insertScope() {
        UUID projectId = UUID.randomUUID();
        UUID convId = UUID.randomUUID();
        UUID stageId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.projects (id, owner_user_id, name) VALUES (?, ?, 'EpochProj')",
                projectId,
                DEMO_USER);
        jdbc.update(
                "INSERT INTO contextflow.conversations (id, project_id, title) VALUES (?, ?, 'Conv')",
                convId,
                projectId);
        jdbc.update(
                "INSERT INTO contextflow.main_stages (id, project_id, conversation_id, stage_order, title) VALUES (?, ?, ?, 1, 'Main 1')",
                stageId,
                projectId,
                convId);
        return new ScopeIds(projectId, convId, stageId);
    }

    private static final class ScopeIds {
        private final UUID projectId;
        private final UUID convId;
        private final UUID stageId;

        private ScopeIds(UUID projectId, UUID convId, UUID stageId) {
            this.projectId = projectId;
            this.convId = convId;
            this.stageId = stageId;
        }
    }
}
