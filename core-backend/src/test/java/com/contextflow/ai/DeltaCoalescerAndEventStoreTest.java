package com.contextflow.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.contextflow.ai.repository.AiRequestEventRecord;
import com.contextflow.ai.repository.AiRequestEventRepository;
import com.contextflow.ai.service.ContinuityEpochBootstrap;
import com.contextflow.ai.service.DeltaCoalescer;
import com.contextflow.ai.service.SseEventBroadcaster;
import com.contextflow.identity.demo.LocalDemoIdentity;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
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
            "contextflow.knowledge.outbox.scheduling-enabled=false",
            "contextflow.ai.worker.scheduling-enabled=false"
        })
@ActiveProfiles("local-demo")
@Testcontainers
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class DeltaCoalescerAndEventStoreTest {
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

    private final AiRequestEventRepository eventRepository;
    private final SseEventBroadcaster broadcaster;
    private final ContinuityEpochBootstrap epochBootstrap;
    private final JdbcTemplate jdbc;

    @BeforeEach
    void cleanup() {
        jdbc.update("DELETE FROM contextflow.projects");
    }

    @Test
    void coalescerFlushesAt200UnicodeCharsOr200MsAndPreservesWhitespaceDeltas() {
        AtomicLong nowMs = new AtomicLong(1_000_000L);
        Clock fakeClock =
                new Clock() {
                    @Override
                    public ZoneId getZone() {
                        return ZoneOffset.UTC;
                    }

                    @Override
                    public Clock withZone(ZoneId zone) {
                        return this;
                    }

                    @Override
                    public Instant instant() {
                        return Instant.ofEpochMilli(nowMs.get());
                    }
                };

        List<String> flushed = new ArrayList<>();
        DeltaCoalescer coalescer = new DeltaCoalescer(200, 200L, fakeClock, flushed::add);

        coalescer.accept("");
        coalescer.accept(null);
        coalescer.accept("Xin ");
        coalescer.accept(" ");
        coalescer.accept("chào");
        assertThat(flushed).isEmpty();

        // Advance time past 200ms threshold -> next delta triggers flush
        nowMs.addAndGet(210L);
        coalescer.accept("!");
        assertThat(flushed).containsExactly("Xin  chào!");

        // Surrogate-pair emojis (each is 1 Unicode code point, 2 UTF-16 chars)
        String hundredEmojis = "🚀".repeat(100);
        coalescer.accept(hundredEmojis);
        assertEquals(1, flushed.size());
        coalescer.accept(hundredEmojis);
        assertEquals(2, flushed.size());
        assertEquals("🚀".repeat(200), flushed.get(1));

        coalescer.accept("tail");
        coalescer.flush();
        assertEquals(3, flushed.size());
        assertEquals("tail", flushed.get(2));
    }

    @Test
    void eventRepositoryIncrementsMonotonicallyGuardsWorkerTokenAndBroadcasts() {
        UUID projectId = UUID.randomUUID();
        UUID convId = UUID.randomUUID();
        UUID stageId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.projects (id, owner_user_id, name) VALUES (?, ?, 'EvProj')",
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
        UUID epochId = epochBootstrap.initializeForMainStage(projectId, convId, stageId);

        UUID reqId = UUID.randomUUID();
        UUID workerToken = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.ai_requests (
                    id, user_id, project_id, conversation_id, main_stage_id, epoch_id,
                    idempotency_key, payload_hash, correlation_id, status,
                    queued_input, worker_token, lease_expires_at, last_event_id
                )
                VALUES (?, ?, ?, ?, ?, ?, 'ev-key', decode(repeat('ab', 32), 'hex'), ?, 'IN_PROGRESS',
                        '{}'::jsonb, ?, now() + interval '90 seconds', 1)
                """,
                reqId,
                DEMO_USER,
                projectId,
                convId,
                stageId,
                epochId,
                UUID.randomUUID(),
                workerToken);
        jdbc.update(
                """
                INSERT INTO contextflow.ai_request_events (request_id, event_id, event_type, payload)
                VALUES (?, 1, 'request.accepted', '{"status":"ACCEPTED"}'::jsonb)
                """,
                reqId);

        List<AiRequestEventRecord> received = new ArrayList<>();
        Runnable unsub = broadcaster.subscribe(reqId, received::add);
        try {
            Optional<AiRequestEventRecord> ev2 =
                    eventRepository.appendWhileInProgress(
                            reqId,
                            workerToken,
                            "assistant.delta",
                            "{\"requestId\":\"" + reqId + "\",\"text\":\"Hello\"}");
            assertTrue(ev2.isPresent());
            assertEquals(2L, ev2.get().getEventId());

            // Stale workerToken must be rejected cleanly
            Optional<AiRequestEventRecord> stale =
                    eventRepository.appendWhileInProgress(
                            reqId,
                            UUID.randomUUID(),
                            "assistant.delta",
                            "{\"requestId\":\"" + reqId + "\",\"text\":\"Stale\"}");
            assertFalse(stale.isPresent());

            List<AiRequestEventRecord> backlog = eventRepository.findEventsAfter(reqId, 1L);
            assertThat(backlog).hasSize(1);
            assertEquals(2L, backlog.getFirst().getEventId());
            assertThat(received).hasSize(1);
        } finally {
            unsub.run();
        }
    }
}
