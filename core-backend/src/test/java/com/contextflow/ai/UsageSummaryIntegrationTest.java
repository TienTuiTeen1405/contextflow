package com.contextflow.ai;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.identity.demo.LocalDemoIdentity;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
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
            "contextflow.knowledge.outbox.scheduling-enabled=false",
            "contextflow.ai.worker.scheduling-enabled=false"
        })
@AutoConfigureMockMvc
@ActiveProfiles("local-demo")
@Testcontainers
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class UsageSummaryIntegrationTest {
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

    private final MockMvcHelper helper = new MockMvcHelper();
    private final org.springframework.test.web.servlet.MockMvc mvc;
    private final JdbcTemplate jdbc;

    private UUID projA;
    private UUID projB;
    private UUID otherUser;

    @BeforeEach
    void setup() {
        jdbc.update("DELETE FROM contextflow.ai_usage_records");
        jdbc.update("DELETE FROM contextflow.ai_execution_audits");
        jdbc.update("DELETE FROM contextflow.user_usage_counters");
        jdbc.update("DELETE FROM contextflow.usage_quota_limits");
        jdbc.update("DELETE FROM contextflow.projects");

        projA = UUID.randomUUID();
        projB = UUID.randomUUID();
        otherUser = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.users (id, email, display_name) VALUES (?, 'other@example.test', 'OtherUser') ON CONFLICT DO NOTHING",
                otherUser);
        jdbc.update(
                "INSERT INTO contextflow.projects (id, owner_user_id, name) VALUES (?, ?, 'Alpha')",
                projA,
                DEMO_USER);
        jdbc.update(
                "INSERT INTO contextflow.projects (id, owner_user_id, name) VALUES (?, ?, 'Beta')",
                projB,
                DEMO_USER);

        // User override (10_000) must beat GLOBAL_DEFAULT (50_000)
        jdbc.update(
                "INSERT INTO contextflow.usage_quota_limits (id, scope_type, scope_id, max_monthly_tokens) VALUES (?, 'GLOBAL_DEFAULT', NULL, 50000)",
                UUID.randomUUID());
        jdbc.update(
                "INSERT INTO contextflow.usage_quota_limits (id, scope_type, scope_id, max_monthly_tokens) VALUES (?, 'USER', ?, 10000)",
                UUID.randomUUID(),
                DEMO_USER);
    }

    @Test
    void returnsUsageSummaryWithQuotaBreakdownActualVsEstimatedAndTenantIsolation()
            throws Exception {
        String currentPeriod = YearMonth.now(ZoneOffset.UTC).toString();
        Instant now = Instant.now();

        jdbc.update(
                """
                INSERT INTO contextflow.user_usage_counters (
                    user_id, period_key, total_input_tokens, total_output_tokens, total_requests, updated_at
                )
                VALUES (?, ?, 1300, 400, 3, now())
                """,
                DEMO_USER,
                currentPeriod);

        UUID callChat = UUID.randomUUID();
        UUID callQuery = UUID.randomUUID();
        UUID callKb = UUID.randomUUID();
        UUID callOther = UUID.randomUUID();

        helper.insertUsage(
                jdbc,
                callChat,
                DEMO_USER,
                projA,
                "CHAT_MAIN",
                "gemini-3.8-flash",
                "USER",
                "PAID",
                1000L,
                400L,
                "COMPLETED",
                "AVAILABLE",
                now);
        helper.insertUsage(
                jdbc,
                callQuery,
                DEMO_USER,
                projA,
                "QUERY_EMBEDDING",
                "gemini-embedding-001",
                "PLATFORM",
                "PAID",
                200L,
                0L,
                "COMPLETED",
                "AVAILABLE",
                now.minusSeconds(10));
        helper.insertUsage(
                jdbc,
                callKb,
                DEMO_USER,
                projB,
                "KB_CHUNK_EMBEDDING",
                "gemini-embedding-001",
                "PLATFORM",
                "UNKNOWN",
                100L,
                0L,
                "FAILED",
                "UNAVAILABLE",
                now.minusSeconds(20));
        // Tenant isolation: another user's usage must NEVER appear
        helper.insertUsage(
                jdbc,
                callOther,
                otherUser,
                projB,
                "CHAT_MAIN",
                "gemini-3.8-flash",
                "USER",
                "FREE",
                9999L,
                9999L,
                "COMPLETED",
                "AVAILABLE",
                now);

        jdbc.update(
                """
                INSERT INTO contextflow.ai_execution_audits (
                    id, correlation_id, provider_call_id, contextflow_user_id, contextflow_project_id,
                    prompt_envelope_version, adapter_version, effective_privacy_tier,
                    estimated_input_tokens, execution_status
                )
                VALUES (?, ?, ?, ?, ?, 'v6.1', 'ai-service/v1', 'PAID', 950, 'COMPLETED')
                """,
                UUID.randomUUID(),
                UUID.randomUUID(),
                callChat,
                DEMO_USER,
                projA);

        mvc.perform(get("/api/v1/me/usage-summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periodYm").value(currentPeriod))
                .andExpect(jsonPath("$.totalInputTokens").value(1300))
                .andExpect(jsonPath("$.totalOutputTokens").value(400))
                .andExpect(jsonPath("$.totalTokens").value(1700))
                .andExpect(jsonPath("$.totalRequests").value(3))
                .andExpect(jsonPath("$.quota.maxMonthlyTokens").value(10000))
                .andExpect(jsonPath("$.quota.quotaRemainingTokens").value(8300))
                .andExpect(jsonPath("$.byProject", hasSize(2)))
                .andExpect(jsonPath("$.byTaskType", hasSize(3)))
                .andExpect(jsonPath("$.recentRecords", hasSize(3)))
                .andExpect(jsonPath("$.recentRecords[0].providerCallId").value(callChat.toString()))
                .andExpect(jsonPath("$.recentRecords[0].usageStatus").value("AVAILABLE"))
                .andExpect(jsonPath("$.recentRecords[0].inputTokens").value(1000))
                .andExpect(jsonPath("$.recentRecords[0].estimatedInputTokens").value(950))
                .andExpect(jsonPath("$.recentRecords[2].usageStatus").value("UNAVAILABLE"));

        // Explicit past period with zero records returns zeroed counters
        mvc.perform(get("/api/v1/me/usage-summary").param("periodYm", "2025-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periodYm").value("2025-01"))
                .andExpect(jsonPath("$.totalTokens").value(0))
                .andExpect(jsonPath("$.byProject", hasSize(0)));

        // Invalid periodYm -> 400 VALIDATION_ERROR
        mvc.perform(get("/api/v1/me/usage-summary").param("periodYm", "2026-13"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    private static final class MockMvcHelper {
        void insertUsage(
                JdbcTemplate jdbc,
                UUID callId,
                UUID userId,
                UUID projectId,
                String taskType,
                String model,
                String ownerScope,
                String tier,
                long inTokens,
                long outTokens,
                String execStatus,
                String usageStatus,
                Instant at) {
            jdbc.update(
                    """
                    INSERT INTO contextflow.ai_usage_records (
                        provider_call_id, correlation_id, contextflow_user_id, contextflow_project_id,
                        task_type, provider, api_interface, model,
                        credential_id, credential_version, owner_scope, credential_tier,
                        attempt_number, occurred_at, accounted_input_tokens, accounted_output_tokens,
                        request_counted, completed_at, execution_status, usage_status, usage
                    )
                    VALUES (?, ?, ?, ?, ?, 'MOCK', 'GEMINI_INTERACTIONS', ?, ?, 1, ?, ?, 1, ?, ?, ?, true, ?, ?, ?, '{}'::jsonb)
                    """,
                    callId,
                    UUID.randomUUID(),
                    userId,
                    projectId,
                    taskType,
                    model,
                    UUID.randomUUID(),
                    ownerScope,
                    tier,
                    java.sql.Timestamp.from(at),
                    inTokens,
                    outTokens,
                    java.sql.Timestamp.from(at),
                    execStatus,
                    usageStatus);
        }
    }
}
