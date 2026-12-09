package com.contextflow.ai.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.contextflow.ai.repository.GenerateSourceTurn;
import com.contextflow.ai.repository.GenerationJob;
import com.contextflow.ai.service.GenerationTask;
import com.contextflow.common.config.AiServiceProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.mock.env.MockEnvironment;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Tag("live-smoke")
@EnabledIfEnvironmentVariable(named = "AI_SERVICE_MOCK", matches = "true")
@Testcontainers
class CondenseLiveSmokeTest {
    private static final String TOKEN = "local-condense-smoke-service-token";

    @Container
    private final GenericContainer<?> ai =
            new GenericContainer<>("contextflow-ai-service:live-smoke")
                    .withEnv("CF_PROVIDER_MODE", "MOCK")
                    .withEnv("CF_INTERNAL_SERVICE_TOKEN", TOKEN)
                    .withExposedPorts(8000)
                    .withCommand(
                            "uvicorn",
                            "app.main:app",
                            "--host",
                            "0.0.0.0",
                            "--port",
                            "8000",
                            "--access-log",
                            "--no-use-colors")
                    .waitingFor(Wait.forHttp("/health"));

    @ParameterizedTest
    @EnumSource(
            value = GenerationTask.class,
            names = {"SUB_BRANCH_CHERRY_PICK_CONDENSE", "SUB_BRANCH_CONDENSE_ALL"})
    void generatesCondenseSummary(GenerationTask task) {
        var json = new ObjectMapper();
        var properties = new AiServiceProperties();
        properties.setBaseUrl(URI.create("http://" + ai.getHost() + ":" + ai.getMappedPort(8000)));
        var client =
                new GenerateAiClient(
                        properties,
                        new MockEnvironment().withProperty("CF_INTERNAL_SERVICE_TOKEN", TOKEN),
                        json,
                        null);
        var job =
                GenerationJob.builder()
                        .task(task)
                        .correlationId(UUID.randomUUID())
                        .payload(
                                json.createObjectNode()
                                        .put("model", "mock")
                                        .put("apiInterface", "INTERACTIONS"))
                        .build();
        var turn = new GenerateSourceTurn(UUID.randomUUID(), 1, 1, "The team chose PostgreSQL.");
        var callId = UUID.randomUUID();

        var result = client.generate(job, callId, "mock-provider-key", List.of(turn));

        assertThat(ai.getLogs()).contains("POST /internal/v1/ai/generate HTTP/1.1\" 200");
        assertThat(result.path("correlation_id").asText())
                .isEqualTo(job.getCorrelationId().toString());
        assertThat(result.path("provider_call_id").asText()).isEqualTo(callId.toString());
        assertThat(result.path("dispatched").asBoolean()).isTrue();
        assertThat(result.at("/parsed_json/summary").asText())
                .startsWith("[MOCK]")
                .contains("history=1,");
    }
}
