package com.contextflow.common.idempotency;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.identity.demo.LocalDemoIdentity;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import org.springframework.transaction.support.TransactionTemplate;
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
class OperationReceiptIntegrationTest {
    private static final String SCOPE_CHAT = "CHAT_REQUEST";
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

    private final OperationReceiptService receiptService;
    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;

    @AfterEach
    void cleanup() {
        jdbcTemplate.update("DELETE FROM contextflow.operation_receipts");
        jdbcTemplate.update("DELETE FROM contextflow.projects");
    }

    @Test
    void canonicalHashIsOrderIndependentForMapsAndOrderSensitiveForArrays() {
        Map<String, Object> nestedA = new LinkedHashMap<>();
        nestedA.put("b", 2);
        nestedA.put("a", 1);

        Map<String, Object> payloadA = new LinkedHashMap<>();
        payloadA.put("projectId", "p1");
        payloadA.put("blocks", List.of("first", "second"));
        payloadA.put("meta", nestedA);

        Map<String, Object> nestedB = new LinkedHashMap<>();
        nestedB.put("a", 1);
        nestedB.put("b", 2);

        Map<String, Object> payloadB = new LinkedHashMap<>();
        payloadB.put("meta", nestedB);
        payloadB.put("blocks", List.of("first", "second"));
        payloadB.put("projectId", "p1");

        byte[] hashA = receiptService.canonicalHash(payloadA);
        byte[] hashB = receiptService.canonicalHash(payloadB);
        assertEquals(32, hashA.length);
        assertArrayEquals(hashA, hashB);

        Map<String, Object> reorderedArray = new LinkedHashMap<>(payloadB);
        reorderedArray.put("blocks", List.of("second", "first"));
        byte[] hashReordered = receiptService.canonicalHash(reorderedArray);
        assertTrue(!java.util.Arrays.equals(hashA, hashReordered));
    }

    @Test
    void rejectsMissingBlankOrOversizedIdempotencyKey() {
        assertThrowsProblem(ErrorCode.VALIDATION_ERROR, () -> receiptService.requireValidKey(null));
        assertThrowsProblem(ErrorCode.VALIDATION_ERROR, () -> receiptService.requireValidKey(""));
        assertThrowsProblem(
                ErrorCode.VALIDATION_ERROR, () -> receiptService.requireValidKey("   "));
        assertThrowsProblem(
                ErrorCode.VALIDATION_ERROR, () -> receiptService.requireValidKey("k".repeat(256)));

        assertEquals("k", receiptService.requireValidKey("k"));
        assertEquals("x".repeat(255), receiptService.requireValidKey("x".repeat(255)));
    }

    @Test
    void replaysMatchingPayloadAndRejectsMismatchedPayloadWith409() {
        UUID projectId = insertProject();
        String key = "idem-chat-" + UUID.randomUUID();
        byte[] hash1 = receiptService.canonicalHash(Map.of("text", "Hello"));
        byte[] hash2 = receiptService.canonicalHash(Map.of("text", "Different"));

        assertTrue(receiptService.findReplay(DEMO_USER, SCOPE_CHAT, key, hash1).isEmpty());

        UUID requestId = UUID.randomUUID();
        OperationReceiptRecord saved =
                receiptService.recordReceipt(
                        DEMO_USER,
                        projectId,
                        SCOPE_CHAT,
                        key,
                        hash1,
                        202,
                        Map.of("requestId", requestId.toString(), "status", "ACCEPTED"),
                        Duration.ofHours(24));
        assertNotNull(saved.getId());
        assertEquals(202, saved.getResponseStatus());

        Optional<OperationReceiptRecord> replay =
                receiptService.findReplay(DEMO_USER, SCOPE_CHAT, key, hash1);
        assertTrue(replay.isPresent());
        assertEquals(requestId.toString(), replay.get().getResultRef().get("requestId").asText());

        assertThrowsProblem(
                ErrorCode.IDEMPOTENCY_KEY_REUSED,
                () -> receiptService.findReplay(DEMO_USER, SCOPE_CHAT, key, hash2));
    }

    @Test
    void failedPrecheckRollsBackAndDoesNotConsumeIdempotencyKey() {
        String key = "idem-rollback-" + UUID.randomUUID();
        byte[] hash = receiptService.canonicalHash(Map.of("text", "First try"));

        ApiProblem ex =
                assertThrows(
                        ApiProblem.class,
                        () ->
                                transactionTemplate.executeWithoutResult(status -> {
                                    receiptService.recordReceipt(
                                            DEMO_USER,
                                            null,
                                            SCOPE_CHAT,
                                            key,
                                            hash,
                                            202,
                                            Map.of("requestId", UUID.randomUUID().toString()),
                                            Duration.ofHours(24));
                                    throw new ApiProblem(
                                            ErrorCode.DISCLOSURE_REQUIRED, "Disclosure required");
                                }));
        assertEquals(ErrorCode.DISCLOSURE_REQUIRED, ex.code());

        Long count =
                jdbcTemplate.queryForObject(
                        "SELECT count(*) FROM contextflow.operation_receipts WHERE idempotency_key = ?",
                        Long.class,
                        key);
        assertEquals(0L, count);

        OperationReceiptRecord afterRetry =
                receiptService.recordReceipt(
                        DEMO_USER,
                        null,
                        SCOPE_CHAT,
                        key,
                        hash,
                        202,
                        Map.of("requestId", UUID.randomUUID().toString()),
                        Duration.ofHours(24));
        assertNotNull(afterRetry.getId());
    }

    @Test
    void expiredReceiptIsIgnoredAndCanBeReplaced() {
        String key = "idem-expired-" + UUID.randomUUID();
        byte[] oldHash = receiptService.canonicalHash(Map.of("text", "Old"));
        byte[] newHash = receiptService.canonicalHash(Map.of("text", "New"));

        jdbcTemplate.update(
                """
                INSERT INTO contextflow.operation_receipts (
                    id, user_id, project_id, operation_scope, idempotency_key,
                    payload_hash, response_status, result_ref, created_at, expires_at
                )
                VALUES (?, ?, NULL, ?, ?, ?, 202, '{"requestId":"old"}'::jsonb,
                        now() - interval '25 hours', now() - interval '1 hour')
                """,
                UUID.randomUUID(),
                DEMO_USER,
                SCOPE_CHAT,
                key,
                oldHash);

        assertTrue(receiptService.findReplay(DEMO_USER, SCOPE_CHAT, key, newHash).isEmpty());

        UUID newReqId = UUID.randomUUID();
        OperationReceiptRecord fresh =
                receiptService.recordReceipt(
                        DEMO_USER,
                        null,
                        SCOPE_CHAT,
                        key,
                        newHash,
                        202,
                        Map.of("requestId", newReqId.toString()),
                        Duration.ofHours(24));
        assertEquals(newReqId.toString(), fresh.getResultRef().get("requestId").asText());
    }

    private UUID insertProject() {
        UUID projectId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO contextflow.projects (id, owner_user_id, name) VALUES (?, ?, 'IdemProj')",
                projectId,
                DEMO_USER);
        return projectId;
    }

    private static void assertThrowsProblem(ErrorCode expected, Runnable action) {
        ApiProblem problem = assertThrows(ApiProblem.class, action::run);
        assertEquals(expected, problem.code());
    }
}
