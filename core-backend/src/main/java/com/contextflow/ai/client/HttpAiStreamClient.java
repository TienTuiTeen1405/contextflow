package com.contextflow.ai.client;

import com.contextflow.ai.client.InternalStreamPayloads.AssistantDeltaPayload;
import com.contextflow.ai.client.InternalStreamPayloads.InternalErrorEnvelope;
import com.contextflow.ai.client.InternalStreamPayloads.ProviderCompletedPayload;
import com.contextflow.ai.client.InternalStreamPayloads.ProviderDispatchedPayload;
import com.contextflow.ai.client.InternalStreamPayloads.ProviderFailurePayload;
import com.contextflow.ai.service.ActiveStreamCancelRegistry;
import com.contextflow.common.config.AiServiceProperties;
import com.contextflow.knowledge.dto.ProviderErrorCategory;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicReference;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * HTTP/1.1 internal SSE client for POST /internal/v1/ai/streams (connect=10s, read=45s,
 * max_retries=0, X-Provider-Credential header never logged, abortable via
 * ActiveStreamCancelRegistry).
 */
@Slf4j
@Component
public class HttpAiStreamClient implements AiStreamClient {
    private static final String STREAMS_PATH = "/internal/v1/ai/streams";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final int DEFAULT_READ_SECONDS = 45;

    private final URI streamsUri;
    private final Environment environment;
    private final ObjectMapper objectMapper;
    private final ActiveStreamCancelRegistry cancelRegistry;
    private final HttpClient httpClient;

    public HttpAiStreamClient(
            AiServiceProperties properties,
            Environment environment,
            ObjectMapper objectMapper,
            ActiveStreamCancelRegistry cancelRegistry) {
        String base = properties.getBaseUrl().toString();
        this.streamsUri =
                URI.create(
                        (base.endsWith("/") ? base.substring(0, base.length() - 1) : base)
                                + STREAMS_PATH);
        this.environment = environment;
        this.objectMapper = objectMapper;
        this.cancelRegistry = cancelRegistry;
        this.httpClient =
                HttpClient.newBuilder()
                        .connectTimeout(CONNECT_TIMEOUT)
                        .version(HttpClient.Version.HTTP_1_1)
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build();
    }

    @Override
    public InternalStreamOutcome streamChat(
            UUID requestId,
            InternalStreamInput input,
            String decryptedUserApiKey,
            AiStreamListener listener) {
        if (decryptedUserApiKey == null || decryptedUserApiKey.isBlank()) {
            return undispatchedFailure(
                    ProviderErrorCategory.CONFIGURATION_BLOCKED, "USER_CREDENTIAL_UNAVAILABLE");
        }
        String serviceToken = environment.getProperty("CF_INTERNAL_SERVICE_TOKEN", "");
        if (serviceToken.isBlank()) {
            log.warn("Missing CF_INTERNAL_SERVICE_TOKEN for internal chat stream.");
            return undispatchedFailure(
                    ProviderErrorCategory.CONFIGURATION_BLOCKED, "SERVICE_AUTH_REQUIRED");
        }

        byte[] requestBody;
        try {
            requestBody = objectMapper.writeValueAsBytes(input);
        } catch (IOException ex) {
            return undispatchedFailure(
                    ProviderErrorCategory.PERMANENT_INPUT_ERROR, "INVALID_STREAM_INPUT");
        }

        int timeoutSec =
                input.getProviderOptions() != null
                                && input.getProviderOptions().getTimeoutSeconds() > 0
                        ? input.getProviderOptions().getTimeoutSeconds()
                        : DEFAULT_READ_SECONDS;

        HttpRequest httpRequest =
                HttpRequest.newBuilder(streamsUri)
                        .timeout(Duration.ofSeconds(timeoutSec))
                        .header("Authorization", "Bearer " + serviceToken.trim())
                        .header("X-Provider-Credential", decryptedUserApiKey)
                        .header("Content-Type", "application/json")
                        .header("Accept", "text/event-stream")
                        .POST(HttpRequest.BodyPublishers.ofByteArray(requestBody))
                        .build();

        AtomicReference<InputStream> streamRef = new AtomicReference<>();
        AtomicReference<CompletableFuture<HttpResponse<InputStream>>> futureRef =
                new AtomicReference<>();
        Runnable abortHandle =
                cancelRegistry.register(
                        requestId,
                        () -> {
                            closeQuietly(streamRef.get());
                            var fut = futureRef.get();
                            if (fut != null) {
                                fut.cancel(true);
                            }
                        });

        StreamTracker tracker = new StreamTracker();
        try {
            if (cancelRegistry.isCancelled(requestId)) {
                return tracker.abortedOutcome();
            }
            CompletableFuture<HttpResponse<InputStream>> responseFuture =
                    httpClient.sendAsync(httpRequest, HttpResponse.BodyHandlers.ofInputStream());
            futureRef.set(responseFuture);

            HttpResponse<InputStream> response = responseFuture.get();
            InputStream bodyStream = response.body();
            streamRef.set(bodyStream);
            if (cancelRegistry.isCancelled(requestId)) {
                closeQuietly(bodyStream);
                return tracker.abortedOutcome();
            }

            if (response.statusCode() != 200) {
                return parseHttpErrorResponse(response.statusCode(), bodyStream);
            }

            return readSseFrames(requestId, input, bodyStream, listener, tracker);
        } catch (CancellationException ex) {
            return tracker.abortedOutcome();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return cancelRegistry.isCancelled(requestId)
                    ? tracker.abortedOutcome()
                    : tracker.transportFailure();
        } catch (ExecutionException ex) {
            if (cancelRegistry.isCancelled(requestId)) {
                return tracker.abortedOutcome();
            }
            log.warn(
                    "Internal chat stream transport error requestId={} exc={}",
                    requestId,
                    ex.getCause() != null
                            ? ex.getCause().getClass().getSimpleName()
                            : ex.getClass().getSimpleName());
            return tracker.transportFailure();
        } catch (IOException ex) {
            if (cancelRegistry.isCancelled(requestId)) {
                return tracker.abortedOutcome();
            }
            log.warn(
                    "Internal chat stream read error requestId={} exc={}",
                    requestId,
                    ex.getClass().getSimpleName());
            return tracker.transportFailure();
        } finally {
            closeQuietly(streamRef.get());
            cancelRegistry.unregister(requestId, abortHandle);
        }
    }

    private InternalStreamOutcome readSseFrames(
            UUID requestId,
            InternalStreamInput input,
            InputStream bodyStream,
            AiStreamListener listener,
            StreamTracker tracker)
            throws IOException {
        try (BufferedReader reader =
                new BufferedReader(new InputStreamReader(bodyStream, StandardCharsets.UTF_8))) {
            String eventType = null;
            StringBuilder data = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                if (cancelRegistry.isCancelled(requestId)) {
                    return tracker.abortedOutcome();
                }
                if (line.isEmpty()) {
                    if (eventType != null || !data.isEmpty()) {
                        InternalStreamOutcome terminal =
                                handleFrame(
                                        input,
                                        eventType != null ? eventType : "message",
                                        data.toString(),
                                        listener,
                                        tracker);
                        if (terminal != null) {
                            return terminal;
                        }
                        eventType = null;
                        data.setLength(0);
                    }
                    continue;
                }
                if (line.startsWith(":")) {
                    continue;
                }
                if (line.startsWith("event:")) {
                    eventType = line.substring(6).trim();
                } else if (line.startsWith("data:")) {
                    if (!data.isEmpty()) {
                        data.append('\n');
                    }
                    data.append(line.substring(5).trim());
                }
            }
            if ((eventType != null || !data.isEmpty()) && !cancelRegistry.isCancelled(requestId)) {
                InternalStreamOutcome terminal =
                        handleFrame(
                                input,
                                eventType != null ? eventType : "message",
                                data.toString(),
                                listener,
                                tracker);
                if (terminal != null) {
                    return terminal;
                }
            }
            return cancelRegistry.isCancelled(requestId)
                    ? tracker.abortedOutcome()
                    : tracker.transportFailure();
        }
    }

    private InternalStreamOutcome handleFrame(
            InternalStreamInput input,
            String eventType,
            String jsonData,
            AiStreamListener listener,
            StreamTracker tracker)
            throws IOException {
        switch (eventType) {
            case "provider.dispatched" -> {
                ProviderDispatchedPayload ev =
                        objectMapper.readValue(jsonData, ProviderDispatchedPayload.class);
                verifyTrace(input, ev.getCorrelationId(), ev.getProviderCallId());
                tracker.markDispatched(ev.getOccurredAt(), ev.getProviderRequestId());
                if (listener != null) {
                    listener.onDispatched(ev);
                }
                return null;
            }
            case "assistant.delta" -> {
                AssistantDeltaPayload ev =
                        objectMapper.readValue(jsonData, AssistantDeltaPayload.class);
                verifyTrace(input, ev.getCorrelationId(), ev.getProviderCallId());
                if (listener != null && ev.getText() != null && !ev.getText().isEmpty()) {
                    listener.onDelta(ev.getText());
                }
                return null;
            }
            case "provider.completed" -> {
                ProviderCompletedPayload ev =
                        objectMapper.readValue(jsonData, ProviderCompletedPayload.class);
                verifyTrace(input, ev.getCorrelationId(), ev.getProviderCallId());
                return InternalStreamOutcome.builder()
                        .completed(true)
                        .dispatched(true)
                        .occurredAt(
                                tracker.occurredAt != null
                                        ? tracker.occurredAt
                                        : ev.getCompletedAt())
                        .completedAt(ev.getCompletedAt())
                        .providerRequestId(tracker.providerRequestId)
                        .assistantText(ev.getAssistantText() == null ? "" : ev.getAssistantText())
                        .nativeOutputSteps(
                                ev.getNativeOutputSteps() == null
                                        ? java.util.List.of()
                                        : ev.getNativeOutputSteps())
                        .finishReason(ev.getFinishReason())
                        .serviceTier(ev.getServiceTier())
                        .usageStatus(
                                ev.getUsageStatus() != null ? ev.getUsageStatus() : "UNAVAILABLE")
                        .usage(ev.getUsage())
                        .build();
            }
            case "provider.failed" -> {
                ProviderFailurePayload ev =
                        objectMapper.readValue(jsonData, ProviderFailurePayload.class);
                verifyTrace(input, ev.getCorrelationId(), ev.getProviderCallId());
                return fromFailurePayload(ev, tracker);
            }
            default -> {
                return null;
            }
        }
    }

    private InternalStreamOutcome parseHttpErrorResponse(int status, InputStream bodyStream)
            throws IOException {
        String body = new String(bodyStream.readAllBytes(), StandardCharsets.UTF_8);
        if (!body.isBlank()) {
            try {
                InternalErrorEnvelope env =
                        objectMapper.readValue(body, InternalErrorEnvelope.class);
                if (env != null && env.getError() != null) {
                    return fromFailurePayload(env.getError(), null);
                }
            } catch (IOException ignored) {
                // Fall back to HTTP status classification.
            }
        }
        if (status == 401 || status == 403) {
            return undispatchedFailure(
                    ProviderErrorCategory.CONFIGURATION_BLOCKED,
                    status == 401 ? "SERVICE_AUTH_REQUIRED" : "SERVICE_AUTH_INVALID");
        }
        if (status == 422 || status == 400) {
            return undispatchedFailure(
                    ProviderErrorCategory.PERMANENT_INPUT_ERROR, "PERMANENT_INPUT_ERROR");
        }
        return InternalStreamOutcome.builder()
                .completed(false)
                .dispatched(false)
                .dispatchUncertain(true)
                .completedAt(Instant.now())
                .errorCategory(ProviderErrorCategory.TRANSIENT_RETRYABLE)
                .errorCode("PROVIDER_UNAVAILABLE")
                .retryable(true)
                .usageStatus("UNAVAILABLE")
                .build();
    }

    private static InternalStreamOutcome fromFailurePayload(
            ProviderFailurePayload ev, StreamTracker tracker) {
        boolean dispatched = ev.isDispatched() || (tracker != null && tracker.dispatched);
        Instant occurredAt =
                ev.getOccurredAt() != null
                        ? ev.getOccurredAt()
                        : (tracker != null ? tracker.occurredAt : null);
        return InternalStreamOutcome.builder()
                .completed(false)
                .dispatched(dispatched)
                .occurredAt(occurredAt)
                .completedAt(ev.getCompletedAt() != null ? ev.getCompletedAt() : Instant.now())
                .providerRequestId(tracker != null ? tracker.providerRequestId : null)
                .usageStatus(ev.getUsageStatus() != null ? ev.getUsageStatus() : "UNAVAILABLE")
                .usage(ev.getUsage())
                .errorCategory(
                        ev.getErrorCategory() != null
                                ? ev.getErrorCategory()
                                : ProviderErrorCategory.UNKNOWN_REQUIRES_REVIEW)
                .errorCode(ev.getErrorCode() != null ? ev.getErrorCode() : "PROVIDER_UNAVAILABLE")
                .retryable(ev.isRetryable())
                .retryAfterSeconds(ev.getRetryAfterSeconds())
                .build();
    }

    private static InternalStreamOutcome undispatchedFailure(
            ProviderErrorCategory category, String errorCode) {
        return InternalStreamOutcome.builder()
                .completed(false)
                .dispatched(false)
                .dispatchUncertain(false)
                .completedAt(Instant.now())
                .errorCategory(category)
                .errorCode(errorCode)
                .retryable(false)
                .usageStatus("UNAVAILABLE")
                .build();
    }

    private static void verifyTrace(
            InternalStreamInput input, UUID correlationId, UUID providerCallId) throws IOException {
        if (!Objects.equals(input.getCorrelationId(), correlationId)
                || !Objects.equals(input.getProviderCallId(), providerCallId)) {
            throw new IOException("Internal SSE trace IDs mismatch.");
        }
    }

    private static void closeQuietly(InputStream stream) {
        if (stream != null) {
            try {
                stream.close();
            } catch (IOException ignored) {
                // Ignore close failures.
            }
        }
    }

    private static final class StreamTracker {
        private boolean dispatched;
        private Instant occurredAt;
        private String providerRequestId;

        private void markDispatched(Instant occurredAt, String providerRequestId) {
            this.dispatched = true;
            this.occurredAt = occurredAt;
            this.providerRequestId = providerRequestId;
        }

        private InternalStreamOutcome abortedOutcome() {
            return InternalStreamOutcome.builder()
                    .completed(false)
                    .aborted(true)
                    .dispatched(dispatched)
                    .dispatchUncertain(!dispatched)
                    .occurredAt(occurredAt)
                    .completedAt(Instant.now())
                    .providerRequestId(providerRequestId)
                    .usageStatus("UNAVAILABLE")
                    .build();
        }

        private InternalStreamOutcome transportFailure() {
            return InternalStreamOutcome.builder()
                    .completed(false)
                    .dispatched(dispatched)
                    .dispatchUncertain(!dispatched)
                    .occurredAt(occurredAt)
                    .completedAt(Instant.now())
                    .providerRequestId(providerRequestId)
                    .errorCategory(ProviderErrorCategory.TRANSIENT_RETRYABLE)
                    .errorCode("PROVIDER_UNAVAILABLE")
                    .retryable(true)
                    .usageStatus("UNAVAILABLE")
                    .build();
        }
    }
}
