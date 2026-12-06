package com.contextflow.context;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.contextflow.context.dto.CompiledContextResult;
import com.contextflow.context.dto.ContentBlockDto;
import com.contextflow.context.dto.ContextCompileRequest;
import com.contextflow.context.dto.SourceOfTruthRequest;
import com.contextflow.context.dto.SourceOfTruthResult;
import com.contextflow.context.port.SourceOfTruthPort;
import com.contextflow.context.service.ContextCompilerService;
import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.knowledge.dto.EmbeddingBatchRequest;
import com.contextflow.knowledge.dto.EmbeddingBatchResponse;
import com.contextflow.knowledge.port.EmbeddingClient;
import com.contextflow.knowledge.port.EmbeddingCredentialProvider;
import com.contextflow.knowledge.service.IndexGenerationBootstrap;
import com.zaxxer.hikari.HikariDataSource;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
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
class ContextCompilerTransactionBoundaryIntegrationTest {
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
    private final DataSource dataSource;
    private final IndexGenerationBootstrap indexGenerationBootstrap;
    private final ContextCompilerService contextCompilerService;

    @MockitoBean private EmbeddingClient embeddingClient;
    @MockitoBean private EmbeddingCredentialProvider credentialProvider;
    @MockitoBean private SourceOfTruthPort sourceOfTruthPort;

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();
        jdbcTemplate.update("DELETE FROM contextflow.projects");
    }

    @Test
    void compileReleasesDbTransactionAndHikariConnectionBeforeRemoteEmbeddingAndSotCalls() {
        bindDemoPrincipal();
        UUID projectId = UUID.randomUUID();
        UUID convId = UUID.randomUUID();
        UUID stageId = UUID.randomUUID();

        jdbcTemplate.update(
                "INSERT INTO contextflow.projects (id, owner_user_id, name, status) VALUES (?, ?, 'Tx Boundary IT', 'ACTIVE')",
                projectId,
                LocalDemoIdentity.USER_ID);
        indexGenerationBootstrap.initializeForProject(projectId);
        jdbcTemplate.update(
                "INSERT INTO contextflow.conversations (id, project_id, title) VALUES (?, ?, 'Conv')",
                convId,
                projectId);
        jdbcTemplate.update(
                "INSERT INTO contextflow.main_stages (id, project_id, conversation_id, stage_order, title) VALUES (?, ?, ?, 1, 'Main 1')",
                stageId,
                projectId,
                convId);

        HikariDataSource hikari = assertInstanceOf(HikariDataSource.class, dataSource);
        when(credentialProvider.resolvePlatformCredential(projectId))
                .thenReturn(Optional.of("AIzaSyTxBoundaryKey"));

        AtomicInteger activeConnectionsDuringEmbeddingHttp = new AtomicInteger(-1);
        when(embeddingClient.embedBatch(any(EmbeddingBatchRequest.class), anyString()))
                .thenAnswer(inv -> {
                    // Let parallel keyword/exact branch finish its fast DB query so any
                    // remaining active Hikari connection would come from compile() holding
                    // a DB transaction open across the HTTP call.
                    Thread.sleep(150);
                    activeConnectionsDuringEmbeddingHttp.set(
                            hikari.getHikariPoolMXBean().getActiveConnections());
                    return EmbeddingBatchResponse.builder()
                            .dispatched(true)
                            .vectors(List.of(Collections.nCopies(1536, 0.01)))
                            .build();
                });

        AtomicBoolean txActiveDuringSot = new AtomicBoolean(true);
        AtomicInteger activeConnectionsDuringSot = new AtomicInteger(-1);
        when(sourceOfTruthPort.retrieve(any(SourceOfTruthRequest.class)))
                .thenAnswer(inv -> {
                    txActiveDuringSot.set(
                            TransactionSynchronizationManager.isActualTransactionActive());
                    activeConnectionsDuringSot.set(
                            hikari.getHikariPoolMXBean().getActiveConnections());
                    return SourceOfTruthResult.empty();
                });

        CompiledContextResult result =
                contextCompilerService.compile(
                        ContextCompileRequest.builder()
                                .projectId(projectId)
                                .conversationId(convId)
                                .mainStageId(stageId)
                                .currentUserContentBlocks(
                                        List.of(
                                                ContentBlockDto.textBlock(
                                                        "Kiểm tra transaction boundary khi gọi embedding HTTP")))
                                .build());

        assertNotNull(result);
        assertEquals(
                0,
                activeConnectionsDuringEmbeddingHttp.get(),
                "compile() must release its Hikari connection before waiting on remote /embeddings HTTP I/O");
        assertFalse(
                txActiveDuringSot.get(),
                "compile() must not hold an active Spring DB transaction during retrieval/SoT calls");
        assertEquals(
                0,
                activeConnectionsDuringSot.get(),
                "No Hikari connection should be held while invoking SourceOfTruthPort");
    }

    private static void bindDemoPrincipal() {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        new LocalDemoIdentity.DemoPrincipal(LocalDemoIdentity.USER_ID),
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_USER"))));
        SecurityContextHolder.setContext(context);
    }
}
