package com.contextflow.ai.client;

import com.contextflow.ai.client.InternalStreamPayloads.InternalUsagePayload;
import com.contextflow.knowledge.dto.ProviderErrorCategory;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InternalStreamOutcome {
    private boolean completed;
    private boolean aborted;
    private boolean dispatched;
    private boolean dispatchUncertain;
    private Instant occurredAt;
    private Instant completedAt;
    private String providerRequestId;
    private String assistantText;
    private List<Map<String, Object>> nativeOutputSteps;
    private String finishReason;
    private String serviceTier;
    private String usageStatus;
    private InternalUsagePayload usage;
    private ProviderErrorCategory errorCategory;
    private String errorCode;
    private boolean retryable;
    private Integer retryAfterSeconds;
}
