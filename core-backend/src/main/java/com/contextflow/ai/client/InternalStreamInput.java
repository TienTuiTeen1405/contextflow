package com.contextflow.ai.client;

import com.contextflow.context.dto.PromptEnvelopeDto;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InternalStreamInput {
    @JsonProperty("correlation_id")
    private UUID correlationId;

    @JsonProperty("provider_call_id")
    private UUID providerCallId;

    @JsonProperty("task_type")
    private String taskType;

    @JsonProperty("provider_options")
    private StreamOptions providerOptions;

    private PromptEnvelopeDto prompt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StreamOptions {
        private String model;

        @JsonProperty("api_interface")
        private String apiInterface;

        private boolean store;
        private boolean stream;

        @JsonProperty("timeout_seconds")
        private int timeoutSeconds;

        @JsonProperty("max_output_tokens")
        private Integer maxOutputTokens;
    }
}
