package com.contextflow.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.contextflow.ai.dto.ChatCreateRequest;
import com.contextflow.ai.dto.ContentBlockInput;
import com.contextflow.ai.dto.LocatorInputDto;
import com.contextflow.ai.dto.MainReferenceInputDto;
import com.contextflow.ai.dto.QuoteInputDto;
import com.contextflow.ai.service.ChatPrecheckResult;
import com.contextflow.ai.service.ChatPrecheckService;
import com.contextflow.ai.service.ContinuityEpochBootstrap;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.common.idempotency.OperationReceiptService;
import com.contextflow.conversation.dto.QuoteSourceKind;
import com.contextflow.conversation.dto.ReferenceGranularity;
import com.contextflow.credential.dto.DeclaredTier;
import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.support.Pg16TestFixtures;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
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
class ChatPrecheckIntegrationTest {
    private static final UUID DEMO_USER = LocalDemoIdentity.USER_ID;
    private static final String PERIOD_KEY =
            DateTimeFormatter.ofPattern("yyyy-MM").withZone(ZoneOffset.UTC).format(Instant.now());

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
        properties.add(
                "CF_CREDENTIAL_KEK_V1", () -> Base64.getEncoder().encodeToString(new byte[32]));
    }

    private final ChatPrecheckService precheckService;
    private final ContinuityEpochBootstrap epochBootstrap;
    private final JdbcTemplate jdbc;

    private UUID projectId;
    private UUID convId;
    private UUID stageId;
    private UUID epochId;
    private UUID otherUserId;

    @BeforeEach
    void setup() {
        jdbc.update("DELETE FROM contextflow.usage_quota_limits");
        jdbc.update("DELETE FROM contextflow.user_usage_counters");
        jdbc.update("DELETE FROM contextflow.ai_usage_records");
        jdbc.update("DELETE FROM contextflow.platform_settings");
        jdbc.update("DELETE FROM contextflow.ai_credentials");
        jdbc.update("DELETE FROM contextflow.projects");
        jdbc.update("DELETE FROM contextflow.users WHERE id <> ?", DEMO_USER);

        otherUserId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.users (id, email, display_name) VALUES (?, 'other-precheck@cf.local', 'Other')",
                otherUserId);

        projectId = insertProject(DEMO_USER, "ACTIVE");
        convId = insertConversation(projectId, "ACTIVE");
        stageId = insertMainStage(projectId, convId, 1, "ACTIVE");
        epochId = epochBootstrap.initializeForMainStage(projectId, convId, stageId);

        insertUserCredential(DEMO_USER, "PAID", "ACTIVE");
    }

    @Test
    void enforcesOwnershipProjectDeletingAndScopeLocks() {
        ChatCreateRequest base = simpleRequest(projectId, convId, stageId, "Hello");
        ChatPrecheckResult ok = precheckService.validateAndResolve(DEMO_USER, base);
        assertEquals(DeclaredTier.PAID, ok.getPrivacy().getEffectivePrivacyTierPlanned());
        assertEquals(epochId, ok.getEpoch().getId());

        // Foreign user gets 404 (not leaked)
        assertProblem(
                ErrorCode.RESOURCE_NOT_FOUND,
                () -> precheckService.validateAndResolve(otherUserId, base));

        // DELETING project -> 409 PROJECT_DELETING
        jdbc.update("UPDATE contextflow.projects SET status = 'DELETING' WHERE id = ?", projectId);
        assertProblem(
                ErrorCode.PROJECT_DELETING,
                () -> precheckService.validateAndResolve(DEMO_USER, base));

        // LOCKED_READONLY stage -> 409 CHAT_SCOPE_LOCKED
        jdbc.update("UPDATE contextflow.projects SET status = 'ACTIVE' WHERE id = ?", projectId);
        jdbc.update(
                "UPDATE contextflow.main_stages SET status = 'LOCKED_READONLY' WHERE id = ?",
                stageId);
        assertProblem(
                ErrorCode.CHAT_SCOPE_LOCKED,
                () -> precheckService.validateAndResolve(DEMO_USER, base));

        // LOCKED_READONLY conversation -> 409 CHAT_SCOPE_LOCKED
        jdbc.update("UPDATE contextflow.main_stages SET status = 'ACTIVE' WHERE id = ?", stageId);
        jdbc.update(
                "UPDATE contextflow.conversations SET status = 'LOCKED_READONLY' WHERE id = ?",
                convId);
        assertProblem(
                ErrorCode.CHAT_SCOPE_LOCKED,
                () -> precheckService.validateAndResolve(DEMO_USER, base));
    }

    @Test
    void enforcesAdm07QuotaLimitsAndUserOverride() {
        jdbc.update(
                """
                INSERT INTO contextflow.user_usage_counters (user_id, period_key, total_input_tokens, total_output_tokens, total_requests)
                VALUES (?, ?, 900, 200, 1)
                """,
                DEMO_USER,
                PERIOD_KEY);
        jdbc.update(
                """
                INSERT INTO contextflow.usage_quota_limits (id, scope_type, scope_id, max_monthly_tokens)
                VALUES (?, 'GLOBAL_DEFAULT', NULL, 1000)
                """,
                UUID.randomUUID());

        ChatCreateRequest req = simpleRequest(projectId, convId, stageId, "Check quota");
        assertProblem(
                ErrorCode.APP_USAGE_LIMIT_EXCEEDED,
                () -> precheckService.validateAndResolve(DEMO_USER, req));

        // Explicit USER override raises user cap above 1100
        jdbc.update(
                """
                INSERT INTO contextflow.usage_quota_limits (id, scope_type, scope_id, max_monthly_tokens)
                VALUES (?, 'USER', ?, 5000)
                """,
                UUID.randomUUID(),
                DEMO_USER);
        assertNotNull(precheckService.validateAndResolve(DEMO_USER, req));

        // PROJECT cap exceeded blocks even if user cap is high
        jdbc.update(
                """
                INSERT INTO contextflow.ai_usage_records (
                    provider_call_id, correlation_id, contextflow_user_id, contextflow_project_id,
                    task_type, provider, api_interface, model, credential_id, credential_version,
                    owner_scope, credential_tier, attempt_number, occurred_at,
                    accounted_input_tokens, accounted_output_tokens, execution_status, usage_status
                )
                VALUES (?, ?, ?, ?, 'CHAT_MAIN', 'MOCK', 'INTERACTIONS', 'gemini-3.8-flash', ?, 1,
                        'USER', 'PAID', 1, now(), 400, 200, 'COMPLETED', 'AVAILABLE')
                """,
                UUID.randomUUID(),
                UUID.randomUUID(),
                DEMO_USER,
                projectId,
                UUID.randomUUID());
        jdbc.update(
                """
                INSERT INTO contextflow.usage_quota_limits (id, scope_type, scope_id, max_monthly_tokens)
                VALUES (?, 'PROJECT', ?, 500)
                """,
                UUID.randomUUID(),
                projectId);
        assertProblem(
                ErrorCode.APP_USAGE_LIMIT_EXCEEDED,
                () -> precheckService.validateAndResolve(DEMO_USER, req));
    }

    @Test
    void validatesQuoteIntegrityMainReferencesAndTier2BudgetLimit() {
        UUID branchTurnId =
                insertCompletedTurn(
                        projectId, convId, stageId, true, "Intro Dùng PostgreSQL chung. End");
        UUID subBranchId = findTurnBranch(branchTurnId);
        String snapshot = "Dùng PostgreSQL chung.";
        String validHash = OperationReceiptService.sha256HexLfNormalized(snapshot);

        UUID otherStageId = insertMainStage(projectId, convId, 2, "LOCKED_READONLY");
        epochBootstrap.initializeForMainStage(projectId, convId, otherStageId);
        UUID chapterId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.chapters (id, project_id, conversation_id, main_stage_id, title, display_order)
                VALUES (?, ?, ?, ?, 'Chap 1', 1)
                """,
                chapterId,
                projectId,
                convId,
                otherStageId);
        UUID chapTurn =
                insertCompletedTurn(
                        projectId,
                        convId,
                        otherStageId,
                        false,
                        "Chapter turn architectural details and decisions ".repeat(6));
        jdbc.update(
                "UPDATE contextflow.turns SET chapter_id = ? WHERE id = ?", chapterId, chapTurn);
        jdbc.update(
                "UPDATE contextflow.chapters SET start_sequence_no = 1, end_sequence_no = 1 WHERE id = ?",
                chapterId);

        String canonicalBranchTurn = "User: Branch Q\nAssistant: Intro Dùng PostgreSQL chung. End";
        int quoteStart = canonicalBranchTurn.indexOf(snapshot);
        int quoteEnd = quoteStart + snapshot.length();

        QuoteInputDto validQuote =
                QuoteInputDto.builder()
                        .quoteRefId("q1")
                        .sourceKind(QuoteSourceKind.SUB_BRANCH_TURN)
                        .sourceId(branchTurnId)
                        .sourceRevision("1")
                        .locator(
                                LocatorInputDto.builder()
                                        .charStart((long) quoteStart)
                                        .charEnd((long) quoteEnd)
                                        .prefixAnchor("Intro ")
                                        .suffixAnchor(" End")
                                        .build())
                        .contentHashSha256Hex(validHash)
                        .snapshotText(snapshot)
                        .build();

        MainReferenceInputDto validMainRef =
                MainReferenceInputDto.builder()
                        .granularity(ReferenceGranularity.CHAPTER)
                        .targetStageId(otherStageId)
                        .targetChapterId(chapterId)
                        .build();

        ChatCreateRequest validReq =
                ChatCreateRequest.builder()
                        .projectId(projectId)
                        .conversationId(convId)
                        .mainStageId(stageId)
                        .userContentBlocks(
                                List.of(
                                        ContentBlockInput.text("Compare "),
                                        ContentBlockInput.quoteRef("q1")))
                        .quotes(List.of(validQuote))
                        .mainReferences(List.of(validMainRef))
                        .build();

        ChatPrecheckResult resolved = precheckService.validateAndResolve(DEMO_USER, validReq);
        assertThat(resolved.getResolvedExplicitReferences()).hasSize(2);
        assertThat(subBranchId).isNotNull();

        // Tampered hash -> 422 INVALID_EXPLICIT_REFERENCE
        QuoteInputDto badHashQuote =
                QuoteInputDto.builder()
                        .quoteRefId("q1")
                        .sourceKind(QuoteSourceKind.SUB_BRANCH_TURN)
                        .sourceId(branchTurnId)
                        .sourceRevision("1")
                        .locator(validQuote.getLocator())
                        .contentHashSha256Hex("0".repeat(64))
                        .snapshotText(snapshot)
                        .build();
        ChatCreateRequest badHashReq =
                ChatCreateRequest.builder()
                        .projectId(projectId)
                        .conversationId(convId)
                        .mainStageId(stageId)
                        .userContentBlocks(List.of(ContentBlockInput.quoteRef("q1")))
                        .quotes(List.of(badHashQuote))
                        .build();
        assertProblem(
                ErrorCode.INVALID_EXPLICIT_REFERENCE,
                () -> precheckService.validateAndResolve(DEMO_USER, badHashReq));

        // Cross-conversation @Main -> 422 INVALID_EXPLICIT_REFERENCE
        UUID otherConv = insertConversation(projectId, "ACTIVE");
        UUID foreignStage = insertMainStage(projectId, otherConv, 1, "ACTIVE");
        ChatCreateRequest foreignMainReq =
                ChatCreateRequest.builder()
                        .projectId(projectId)
                        .conversationId(convId)
                        .mainStageId(stageId)
                        .userContentBlocks(List.of(ContentBlockInput.text("Check @Main")))
                        .mainReferences(
                                List.of(
                                        MainReferenceInputDto.builder()
                                                .granularity(ReferenceGranularity.STAGE)
                                                .targetStageId(foreignStage)
                                                .build()))
                        .build();
        assertProblem(
                ErrorCode.INVALID_EXPLICIT_REFERENCE,
                () -> precheckService.validateAndResolve(DEMO_USER, foreignMainReq));

        // Exceed Tier-2 30% SoftCap (set soft cap small = 100 tokens -> Tier-2 max 30 tokens)
        jdbc.update(
                """
                INSERT INTO contextflow.platform_settings (setting_key, setting_value)
                VALUES ('max_input_tokens_soft_cap', '100'::jsonb)
                """);
        ApiProblem budgetEx =
                assertThrows(
                        ApiProblem.class,
                        () -> precheckService.validateAndResolve(DEMO_USER, validReq));
        assertEquals(ErrorCode.EXPLICIT_REFERENCE_BUDGET_EXCEEDED, budgetEx.code());
        assertNotNull(budgetEx.details());
        assertTrue(budgetEx.details().has("estimatedTokens"));
        assertTrue(budgetEx.details().has("maxAllowedTokens"));
        assertThat(budgetEx.details().get("referenceBreakdown").isArray()).isTrue();
    }

    @Test
    void throwsStageContextLimitWhenNativeContinuityExceedsSoftCap() {
        UUID turnId =
                insertCompletedTurn(
                        projectId,
                        convId,
                        stageId,
                        false,
                        "Very long previous response ".repeat(60));
        String longNativeOutput = "Repeated long context ".repeat(30);
        jdbc.update(
                """
                INSERT INTO contextflow.continuity_turn_entries (project_id, conversation_id, epoch_id, ordinal, turn_id, native_output_steps)
                VALUES (?, ?, ?, 1, ?, (?)::json)
                """,
                projectId,
                convId,
                epochId,
                turnId,
                "[{\"type\":\"model_output\",\"text\":\"" + longNativeOutput + "\"}]");
        jdbc.update(
                """
                INSERT INTO contextflow.platform_settings (setting_key, setting_value)
                VALUES ('max_input_tokens_soft_cap', '40'::jsonb)
                """);

        ChatCreateRequest req = simpleRequest(projectId, convId, stageId, "Continue");
        assertProblem(
                ErrorCode.STAGE_CONTEXT_LIMIT,
                () -> precheckService.validateAndResolve(DEMO_USER, req));
    }

    @Test
    void throwsStageContextLimitWhenIncomingMessagePushesContinuityOverSoftCap() {
        UUID turnId = insertCompletedTurn(projectId, convId, stageId, false, "Short reply");
        jdbc.update(
                """
                INSERT INTO contextflow.continuity_turn_entries (project_id, conversation_id, epoch_id, ordinal, turn_id, native_output_steps)
                VALUES (?, ?, ?, 1, ?, '[{"type":"model_output","text":"ok"}]'::json)
                """,
                projectId,
                convId,
                epochId,
                turnId);
        jdbc.update(
                """
                INSERT INTO contextflow.platform_settings (setting_key, setting_value)
                VALUES ('max_input_tokens_soft_cap', '40'::jsonb)
                ON CONFLICT (setting_key) DO UPDATE SET setting_value = excluded.setting_value
                """);
        try {
            ChatCreateRequest req =
                    simpleRequest(projectId, convId, stageId, "Incoming message ".repeat(25));
            assertProblem(
                    ErrorCode.STAGE_CONTEXT_LIMIT,
                    () -> precheckService.validateAndResolve(DEMO_USER, req));
        } finally {
            jdbc.update(
                    "DELETE FROM contextflow.platform_settings WHERE setting_key = 'max_input_tokens_soft_cap'");
        }
    }

    @Test
    void oldLargeContinuityEntryOutsideEightTurnWindowDoesNotTriggerBranchLimit() {
        var anchor = insertCompletedTurn(projectId, convId, stageId, false, "anchor");
        var branch =
                Pg16TestFixtures.insertSubBranch(
                        jdbc, projectId, convId, stageId, anchor, "Window");
        var branchEpoch = UUID.randomUUID();
        jdbc.update(
                "UPDATE contextflow.main_stages SET status='LOCKED_READONLY' WHERE id=?", stageId);
        jdbc.update(
                """
                INSERT INTO contextflow.continuity_epochs(id,project_id,conversation_id,main_stage_id,
                    sub_branch_id,route_kind,route_id,epoch_no,status,provider,api_interface,model,compatibility_key)
                VALUES (?, ?, ?, ?, ?, 'SUB_BRANCH', ?, 1, 'ACTIVE', 'GEMINI', 'INTERACTIONS', 'mock', ?)
                """,
                branchEpoch,
                projectId,
                convId,
                stageId,
                branch,
                branch,
                new byte[] {1, 2, 3});
        var user = LocalDemoIdentity.USER_ID;
        var oldTurn =
                Pg16TestFixtures.insertTurn(
                        jdbc, user, projectId, convId, stageId, branch, 1, "old", "old");
        jdbc.update(
                """
                INSERT INTO contextflow.continuity_turn_entries(project_id,conversation_id,epoch_id,ordinal,turn_id,native_output_steps)
                VALUES (?, ?, ?, 1, ?, ?::json)
                """,
                projectId,
                convId,
                branchEpoch,
                oldTurn,
                "[\"" + "x".repeat(10000) + "\"]");
        for (int ordinal = 2; ordinal <= 8; ordinal++) {
            var turn =
                    Pg16TestFixtures.insertTurn(
                            jdbc, user, projectId, convId, stageId, branch, ordinal, "q", "a");
            jdbc.update(
                    """
                    INSERT INTO contextflow.continuity_turn_entries(project_id,conversation_id,epoch_id,ordinal,turn_id,native_output_steps)
                    VALUES (?, ?, ?, ?, ?, '[]'::json)
                    """,
                    projectId,
                    convId,
                    branchEpoch,
                    ordinal,
                    turn);
        }
        jdbc.update(
                "INSERT INTO contextflow.platform_settings(setting_key,setting_value) VALUES ('max_input_tokens_soft_cap','100'::jsonb) ON CONFLICT(setting_key) DO UPDATE SET setting_value=excluded.setting_value");
        try {
            var request =
                    ChatCreateRequest.builder()
                            .projectId(projectId)
                            .conversationId(convId)
                            .mainStageId(stageId)
                            .subBranchId(branch)
                            .userContentBlocks(List.of(ContentBlockInput.text("Continue")))
                            .build();
            precheckService.validateAndResolve(DEMO_USER, request);
        } finally {
            jdbc.update(
                    "DELETE FROM contextflow.platform_settings WHERE setting_key='max_input_tokens_soft_cap'");
        }
    }

    private ChatCreateRequest simpleRequest(UUID pid, UUID cid, UUID sid, String text) {
        return ChatCreateRequest.builder()
                .projectId(pid)
                .conversationId(cid)
                .mainStageId(sid)
                .userContentBlocks(List.of(ContentBlockInput.text(text)))
                .build();
    }

    private UUID insertProject(UUID ownerId, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.projects (id, owner_user_id, name, status) VALUES (?, ?, 'P', ?)",
                id,
                ownerId,
                status);
        return id;
    }

    private UUID insertConversation(UUID pid, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.conversations (id, project_id, title, status) VALUES (?, ?, 'C', ?)",
                id,
                pid,
                status);
        return id;
    }

    private UUID insertMainStage(UUID pid, UUID cid, int order, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.main_stages (id, project_id, conversation_id, stage_order, title, status) VALUES (?, ?, ?, ?, 'S', ?)",
                id,
                pid,
                cid,
                order,
                status);
        return id;
    }

    private UUID insertEpoch(UUID pid, UUID cid, UUID sid) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.continuity_epochs (
                    id, project_id, conversation_id, main_stage_id,
                    route_kind, route_id, epoch_no, status, provider, api_interface, model, compatibility_key
                )
                VALUES (?, ?, ?, ?, 'MAIN', ?, 1, 'ACTIVE', 'MOCK', 'INTERACTIONS', 'gemini-3.8-flash', decode(repeat('ab', 32), 'hex'))
                """,
                id,
                pid,
                cid,
                sid,
                sid);
        return id;
    }

    private void insertUserCredential(UUID userId, String tier, String status) {
        jdbc.update(
                """
                INSERT INTO contextflow.ai_credentials (
                    id, owner_scope, owner_user_id, credential_version, status, masked_label,
                    encrypted_secret, wrapped_dek, kek_version, declared_tier, verified_at
                )
                VALUES (?, 'USER', ?, 1, ?, '****test', 'x'::bytea, 'y'::bytea, 'v1', ?, now())
                """,
                UUID.randomUUID(),
                userId,
                status,
                tier);
    }

    private UUID insertCompletedTurn(
            UUID pid, UUID cid, UUID sid, boolean inSubBranch, String assistantText) {
        UUID reqId = UUID.randomUUID();
        UUID eid =
                jdbc.queryForObject(
                        "SELECT id FROM contextflow.continuity_epochs WHERE main_stage_id = ? AND sub_branch_id IS NULL LIMIT 1",
                        UUID.class,
                        sid);
        jdbc.update(
                """
                INSERT INTO contextflow.ai_requests (
                    id, user_id, project_id, conversation_id, main_stage_id, epoch_id,
                    idempotency_key, payload_hash, correlation_id, status, finished_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, decode(repeat('cd', 32), 'hex'), ?, 'COMPLETED', now())
                """,
                reqId,
                DEMO_USER,
                pid,
                cid,
                sid,
                eid,
                "k-" + reqId,
                UUID.randomUUID());

        UUID turnId = UUID.randomUUID();
        Long seq =
                jdbc.queryForObject(
                        "SELECT COALESCE(MAX(sequence_no), 0) + 1 FROM contextflow.turns WHERE main_stage_id = ? AND sub_branch_id IS NULL",
                        Long.class,
                        sid);
        if (!inSubBranch) {
            jdbc.update(
                    """
                    INSERT INTO contextflow.turns (
                        id, project_id, conversation_id, main_stage_id, request_id,
                        sequence_no, user_content_blocks, assistant_text
                    )
                    VALUES (?, ?, ?, ?, ?, ?, '[{"type":"TEXT","text":"Q"}]'::jsonb, ?)
                    """,
                    turnId,
                    pid,
                    cid,
                    sid,
                    reqId,
                    seq,
                    assistantText);
            return turnId;
        }

        UUID anchorId = insertCompletedTurn(pid, cid, sid, false, "Anchor");
        UUID branchId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.sub_branches (
                    id, project_id, conversation_id, main_stage_id, anchor_turn_id, title
                )
                VALUES (?, ?, ?, ?, ?, 'Sub')
                """,
                branchId,
                pid,
                cid,
                sid,
                anchorId);
        jdbc.update(
                """
                INSERT INTO contextflow.turns (
                    id, project_id, conversation_id, main_stage_id, sub_branch_id, request_id,
                    sequence_no, user_content_blocks, assistant_text
                )
                VALUES (?, ?, ?, ?, ?, ?, 1, '[{"type":"TEXT","text":"Branch Q"}]'::jsonb, ?)
                """,
                turnId,
                pid,
                cid,
                sid,
                branchId,
                reqId,
                assistantText);
        return turnId;
    }

    private UUID findTurnBranch(UUID turnId) {
        return jdbc.queryForObject(
                "SELECT sub_branch_id FROM contextflow.turns WHERE id = ?", UUID.class, turnId);
    }

    private static void assertProblem(ErrorCode expected, Runnable action) {
        ApiProblem ex = assertThrows(ApiProblem.class, action::run);
        assertEquals(expected, ex.code());
    }
}
