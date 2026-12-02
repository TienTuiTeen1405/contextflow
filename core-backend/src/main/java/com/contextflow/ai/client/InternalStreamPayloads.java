package com.contextflow.ai.client;

import com.contextflow.knowledge.dto.ProviderErrorCategory;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

public final class InternalStreamPayloads {
    private InternalStreamPayloads() {}

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ProviderDispatchedPayload {
        @JsonProperty("correlation_id")
        private UUID correlationId;

        @JsonProperty("provider_call_id")
        private UUID providerCallId;

        @JsonProperty("occurred_at")
        private Instant occurredAt;

        @JsonProperty("provider_request_id")
        private String providerRequestId;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AssistantDeltaPayload {
        @JsonProperty("correlation_id")
        private UUID correlationId;

        @JsonProperty("provider_call_id")
        private UUID providerCallId;

        private String text;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ProviderCompletedPayload {
        @JsonProperty("correlation_id")
        private UUID correlationId;

        @JsonProperty("provider_call_id")
        private UUID providerCallId;

        @JsonProperty("assistant_text")
        private String assistantText;

        @JsonProperty("native_output_steps")
        private List<Map<String, Object>> nativeOutputSteps;

        @JsonProperty("finish_reason")
        private String finishReason;

        @JsonProperty("service_tier")
        private String serviceTier;

        @JsonProperty("completed_at")
        private Instant completedAt;

        @JsonProperty("usage_status")
        private String usageStatus;

        private InternalUsagePayload usage;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ProviderFailurePayload {
        @JsonProperty("correlation_id")
        private UUID correlationId;

        @JsonProperty("provider_call_id")
        private UUID providerCallId;

        private boolean dispatched;

        @JsonProperty("occurred_at")
        private Instant occurredAt;

        @JsonProperty("completed_at")
        private Instant completedAt;

        @JsonProperty("error_category")
        private ProviderErrorCategory errorCategory;

        @JsonProperty("error_code")
        private String errorCode;

        private boolean retryable;

        @JsonProperty("retry_after_seconds")
        private Integer retryAfterSeconds;

        @JsonProperty("usage_status")
        private String usageStatus;

        private InternalUsagePayload usage;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class InternalErrorEnvelope {
        private ProviderFailurePayload error;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class InternalUsagePayload {
        @JsonProperty("input_tokens")
        private Long inputTokens;

        @JsonProperty("output_tokens")
        private Long outputTokens;

        @JsonProperty("total_tokens")
        private Long totalTokens;

        @JsonProperty("cached_tokens")
        private Long cachedTokens;

        @JsonProperty("reasoning_tokens")
        private Long reasoningTokens;
    }
}
