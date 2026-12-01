package com.contextflow.knowledge;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.knowledge.dto.EmbeddingBatchRequest;
import com.contextflow.knowledge.dto.EmbeddingBatchResponse;
import com.contextflow.knowledge.dto.KnowledgeIngestionResult;
import com.contextflow.knowledge.dto.TurnContentBlockDto;
import com.contextflow.knowledge.dto.TurnIngestionRequest;
import com.contextflow.knowledge.port.EmbeddingClient;
import com.contextflow.knowledge.service.IndexGenerationBootstrap;
import com.contextflow.knowledge.service.KnowledgeIngestionService;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(
        properties = {
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties",
            "CF_PLATFORM_EMBEDDING_CREDENTIAL=AIzaSyRuntimeScheduleTestKey",
            "contextflow.knowledge.outbox.poll-interval-ms=200",
            "contextflow.knowledge.outbox.initial-delay-ms=100"
        })
@ActiveProfiles("local-demo")
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class EmbeddingOutboxRuntimeSchedulingIntegrationTest {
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

    private final JdbcTemplate jdbcTemplate;
    private final IndexGenerationBootstrap indexGenerationBootstrap;
    private final KnowledgeIngestionService ingestionService;

    @MockitoBean private EmbeddingClient embeddingClient;

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM contextflow.projects");
    }

    @Test
    void scheduledRuntimeAutomaticallyEmbedsPendingOutboxWithoutManualInvocation()
            throws InterruptedException {
        List<Double> vector = Collections.nCopies(1536, 0.03125);
        when(embeddingClient.embedBatch(any(EmbeddingBatchRequest.class), anyString()))
                .thenReturn(
                        EmbeddingBatchResponse.builder()
                                .dispatched(true)
                                .vectors(List.of(vector))
                                .build());

        UUID projectId = UUID.randomUUID();
        jdbcTemplate.update(
                """
                INSERT INTO contextflow.projects (id, owner_user_id, name, status)
                VALUES (?, ?, 'Scheduled Runtime Outbox Project', 'ACTIVE')
                """,
                projectId,
                LocalDemoIdentity.USER_ID);
        indexGenerationBootstrap.initializeForProject(projectId);

        KnowledgeIngestionResult ingested =
                ingestionService.ingestCommittedMainTurn(
                        TurnIngestionRequest.builder()
                                .projectId(projectId)
                                .conversationId(UUID.randomUUID())
                                .mainStageId(UUID.randomUUID())
                                .turnId(UUID.randomUUID())
                                .userContentBlocks(
                                        List.of(
                                                TurnContentBlockDto.textBlock(
                                                        "Kích hoạt background embedding scheduler thật trên PG16.")))
                                .assistantText(
                                        "Scheduler phải tự poll embedding_outbox mà không cần gọi tay processNextBatch.")
                                .build());

        assertFalse(ingested.isSkipped());
        assertEquals(1, ingested.getChunkIds().size());
        assertEquals(1, ingested.getOutboxIds().size());

        UUID chunkId = ingested.getChunkIds().getFirst();
        UUID outboxId = ingested.getOutboxIds().getFirst();

        Instant deadline = Instant.now().plus(Duration.ofSeconds(10));
        String status = null;
        Boolean hasEmbedding = Boolean.FALSE;
        while (Instant.now().isBefore(deadline)) {
            status =
                    jdbcTemplate.queryForObject(
                            "SELECT status FROM contextflow.embedding_outbox WHERE id = ?",
                            String.class,
                            outboxId);
            hasEmbedding =
                    jdbcTemplate.queryForObject(
                            "SELECT embedding IS NOT NULL FROM contextflow.knowledge_chunks WHERE id = ?",
                            Boolean.class,
                            chunkId);
            if ("COMPLETED".equals(status) && Boolean.TRUE.equals(hasEmbedding)) {
                break;
            }
            Thread.sleep(100);
        }

        assertEquals("COMPLETED", status);
        assertEquals(Boolean.TRUE, hasEmbedding);
        verify(embeddingClient, atLeastOnce())
                .embedBatch(any(EmbeddingBatchRequest.class), eq("AIzaSyRuntimeScheduleTestKey"));
    }
}
