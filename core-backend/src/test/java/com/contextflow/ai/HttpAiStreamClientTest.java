package com.contextflow.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.contextflow.ai.client.AiStreamClient;
import com.contextflow.ai.client.AiStreamClient.AiStreamListener;
import com.contextflow.ai.client.HttpAiStreamClient;
import com.contextflow.ai.client.InternalStreamInput;
import com.contextflow.ai.client.InternalStreamInput.StreamOptions;
import com.contextflow.ai.client.InternalStreamOutcome;
import com.contextflow.ai.client.InternalStreamPayloads.ProviderDispatchedPayload;
import com.contextflow.ai.service.ActiveStreamCancelRegistry;
import com.contextflow.common.config.AiServiceProperties;
import com.contextflow.context.dto.ContentBlockDto;
import com.contextflow.context.dto.CurrentUserRequestDto;
import com.contextflow.context.dto.EvidenceSufficiency;
import com.contextflow.context.dto.IntelligenceBackgroundDto;
import com.contextflow.context.dto.IntelligenceContextDto;
import com.contextflow.context.dto.IntelligenceInstructionsDto;
import com.contextflow.context.dto.IntentContextDto;
import com.contextflow.context.dto.KnowledgeAndEvidenceDto;
import com.contextflow.context.dto.PromptEnvelopeDto;
import com.contextflow.context.dto.ResponseInstructionsDto;
import com.contextflow.context.dto.RetrievalStatus;
import com.contextflow.knowledge.dto.ProviderErrorCategory;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class HttpAiStreamClientTest {
    private static final UUID CORR_ID = UUID.fromString("64254ba2-ba13-4a15-af4b-8e262140d080");
    private static final UUID CALL_ID = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa");
    private static final String SERVICE_TOKEN = "internal-test-token-24chars-min";
    private static final String USER_KEY = "AIza-secret-user-key-9999";

    private HttpServer server;
    private ObjectMapper objectMapper;
    private ActiveStreamCancelRegistry cancelRegistry;
    private AiStreamClient client;

    @BeforeEach
    void setup() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        objectMapper = new ObjectMapper().findAndRegisterModules();
        cancelRegistry = new ActiveStreamCancelRegistry();

        AiServiceProperties props = new AiServiceProperties();
        props.setBaseUrl(URI.create("http://127.0.0.1:" + server.getAddress().getPort()));
        props.setProviderMode("MOCK");

        MockEnvironment env =
                new MockEnvironment().withProperty("CF_INTERNAL_SERVICE_TOKEN", SERVICE_TOKEN);
        client = new HttpAiStreamClient(props, env, objectMapper, cancelRegistry);
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void streamsCompletedSseFixtureWithAuthHeadersAndZeroBusinessIds() throws Exception {
        String sseFixture =
                Files.readString(
                        Path.of("..", "contracts", "fixtures", "internal", "completed.sse"));
        AtomicReference<String> authHeader = new AtomicReference<>();
        AtomicReference<String> credHeader = new AtomicReference<>();
        AtomicReference<String> rawBody = new AtomicReference<>();

        server.createContext(
                "/internal/v1/ai/streams",
                exchange -> {
                    authHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
                    credHeader.set(exchange.getRequestHeaders().getFirst("X-Provider-Credential"));
                    rawBody.set(
                            new String(
                                    exchange.getRequestBody().readAllBytes(),
                                    StandardCharsets.UTF_8));
                    byte[] bytes = sseFixture.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type", "text/event-stream");
                    exchange.sendResponseHeaders(200, bytes.length);
                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(bytes);
                    }
                });

        List<ProviderDispatchedPayload> dispatched = new ArrayList<>();
        List<String> deltas = new ArrayList<>();

        InternalStreamOutcome outcome =
                client.streamChat(
                        UUID.randomUUID(),
                        sampleInput(),
                        USER_KEY,
                        new AiStreamListener() {
                            @Override
                            public void onDispatched(ProviderDispatchedPayload event) {
                                dispatched.add(event);
                            }

                            @Override
                            public void onDelta(String text) {
                                deltas.add(text);
                            }
                        });

        assertEquals("Bearer " + SERVICE_TOKEN, authHeader.get());
        assertEquals(USER_KEY, credHeader.get());
        JsonNode sent = objectMapper.readTree(rawBody.get());
        assertFalse(sent.has("user_id"));
        assertFalse(sent.has("project_id"));
        assertFalse(sent.has("turn_id"));
        assertEquals("CHAT_MAIN", sent.get("task_type").asText());
        assertFalse(sent.at("/provider_options/store").asBoolean());
        assertTrue(sent.at("/provider_options/stream").asBoolean());

        assertTrue(outcome.isCompleted());
        assertTrue(outcome.isDispatched());
        assertFalse(outcome.isDispatchUncertain());
        assertEquals(1, dispatched.size());
        assertThat(deltas).containsExactly("Phản hồi nội bộ.");
        assertEquals("Phản hồi nội bộ.", outcome.getAssistantText());
        assertThat(outcome.getNativeOutputSteps()).hasSize(1);
        assertEquals("STOP", outcome.getFinishReason());
        assertEquals("UNAVAILABLE", outcome.getUsageStatus());
    }

    @Test
    void parsesFailedSseFixtureAndNeverLeaksUserKeyInError() throws Exception {
        String failedFixture =
                Files.readString(Path.of("..", "contracts", "fixtures", "internal", "failed.sse"));
        server.createContext(
                "/internal/v1/ai/streams",
                exchange -> {
                    byte[] bytes = failedFixture.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type", "text/event-stream");
                    exchange.sendResponseHeaders(200, bytes.length);
                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(bytes);
                    }
                });

        InternalStreamOutcome outcome =
                client.streamChat(
                        UUID.randomUUID(),
                        sampleInput(),
                        USER_KEY,
                        new AiStreamListener() {
                            @Override
                            public void onDispatched(ProviderDispatchedPayload event) {}

                            @Override
                            public void onDelta(String text) {}
                        });

        assertFalse(outcome.isCompleted());
        assertTrue(outcome.isDispatched());
        assertEquals(ProviderErrorCategory.RATE_LIMIT_RETRYABLE, outcome.getErrorCategory());
        assertEquals("PROVIDER_RATE_LIMITED", outcome.getErrorCode());
        assertEquals(12, outcome.getRetryAfterSeconds());
        assertTrue(outcome.isRetryable());
    }

    @Test
    void mapsHttp502InternalErrorWithoutSendingDispatchSignal() throws Exception {
        String errorJson =
                """
                {
                  "error": {
                    "correlation_id": "64254ba2-ba13-4a15-af4b-8e262140d080",
                    "provider_call_id": "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa",
                    "dispatched": false,
                    "occurred_at": null,
                    "completed_at": "2026-11-26T00:00:00Z",
                    "error_category": "CONFIGURATION_BLOCKED",
                    "error_code": "INVALID_API_KEY",
                    "retryable": false,
                    "retry_after_seconds": null,
                    "usage_status": "UNAVAILABLE",
                    "usage": {"input_tokens": null, "output_tokens": null, "total_tokens": null, "cached_tokens": null, "reasoning_tokens": null}
                  }
                }
                """;
        server.createContext(
                "/internal/v1/ai/streams",
                exchange -> {
                    byte[] bytes = errorJson.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    exchange.sendResponseHeaders(502, bytes.length);
                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(bytes);
                    }
                });

        InternalStreamOutcome outcome =
                client.streamChat(
                        UUID.randomUUID(),
                        sampleInput(),
                        USER_KEY,
                        new AiStreamListener() {
                            @Override
                            public void onDispatched(ProviderDispatchedPayload event) {}

                            @Override
                            public void onDelta(String text) {}
                        });

        assertFalse(outcome.isCompleted());
        assertFalse(outcome.isDispatched());
        assertFalse(outcome.isDispatchUncertain());
        assertEquals(ProviderErrorCategory.CONFIGURATION_BLOCKED, outcome.getErrorCategory());
        assertEquals("INVALID_API_KEY", outcome.getErrorCode());
        assertNull(outcome.getRetryAfterSeconds());
    }

    @Test
    void abortViaCancelRegistryInterruptsOpenUpstreamStreamImmediately() throws Exception {
        UUID requestId = UUID.randomUUID();
        CountDownLatch dispatchedReceived = new CountDownLatch(1);
        CountDownLatch releaseServer = new CountDownLatch(1);

        server.createContext(
                "/internal/v1/ai/streams",
                exchange -> {
                    exchange.getResponseHeaders().set("Content-Type", "text/event-stream");
                    exchange.sendResponseHeaders(200, 0);
                    String frame =
                            "event: provider.dispatched\n"
                                    + "data: {\"correlation_id\":\""
                                    + CORR_ID
                                    + "\",\"provider_call_id\":\""
                                    + CALL_ID
                                    + "\",\"occurred_at\":\"2026-11-26T00:00:00Z\",\"provider_request_id\":null}\n\n";
                    OutputStream os = exchange.getResponseBody();
                    os.write(frame.getBytes(StandardCharsets.UTF_8));
                    os.flush();
                    try {
                        releaseServer.await(5, TimeUnit.SECONDS);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                });

        try (var pool = Executors.newSingleThreadExecutor()) {
            var future =
                    pool.submit(() ->
                            client.streamChat(
                                    requestId,
                                    sampleInput(),
                                    USER_KEY,
                                    new AiStreamListener() {
                                        @Override
                                        public void onDispatched(ProviderDispatchedPayload event) {
                                            dispatchedReceived.countDown();
                                        }

                                        @Override
                                        public void onDelta(String text) {}
                                    }));

            assertTrue(dispatchedReceived.await(5, TimeUnit.SECONDS));
            cancelRegistry.cancel(requestId);
            InternalStreamOutcome outcome = future.get(5, TimeUnit.SECONDS);
            releaseServer.countDown();

            assertFalse(outcome.isCompleted());
            assertTrue(outcome.isAborted());
            assertTrue(outcome.isDispatched());
            assertNotNull(outcome.getOccurredAt());
        }
    }

    private static InternalStreamInput sampleInput() {
        return InternalStreamInput.builder()
                .correlationId(CORR_ID)
                .providerCallId(CALL_ID)
                .taskType("CHAT_MAIN")
                .providerOptions(
                        StreamOptions.builder()
                                .model("gemini-3.8-flash")
                                .apiInterface("INTERACTIONS")
                                .store(false)
                                .stream(true)
                                .timeoutSeconds(45)
                                .build())
                .prompt(
                        PromptEnvelopeDto.builder()
                                .platformPolicy("Policy")
                                .currentUserRequest(
                                        CurrentUserRequestDto.builder()
                                                .contentBlocks(
                                                        List.of(ContentBlockDto.textBlock("Hi")))
                                                .build())
                                .intelligenceContext(
                                        IntelligenceContextDto.builder()
                                                .background(
                                                        IntelligenceBackgroundDto.builder().build())
                                                .instructions(
                                                        IntelligenceInstructionsDto.builder()
                                                                .build())
                                                .build())
                                .knowledgeAndEvidence(KnowledgeAndEvidenceDto.builder().build())
                                .responseInstructions(
                                        ResponseInstructionsDto.builder()
                                                .intentContext(new IntentContextDto())
                                                .evidenceSufficiency(EvidenceSufficiency.SUFFICIENT)
                                                .retrievalStatus(RetrievalStatus.COMPLETE)
                                                .build())
                                .build())
                .build();
    }
}
